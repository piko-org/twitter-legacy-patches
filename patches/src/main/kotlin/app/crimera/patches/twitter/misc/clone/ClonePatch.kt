/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.twitter.misc.clone

import app.crimera.patches.twitter.utils.Constants.COMPATIBILITY_X
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.string
import app.morphe.patcher.util.getReference
import app.morphe.patcher.util.matchAllMethodIndicesForEach
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val ORIGINAL_PACKAGE_NAME = "com.twitter.android"

/**
 * Code that compares against or targets the installed package. The app builds its content provider
 * authorities from the constant in AuthorityConfig, which the application delegate checks again.
 * Other uses report the client's identity to the server and must keep the original name.
 */
private val installedPackageFingerprints =
    listOf(
        Fingerprint(
            definingClass = "Lcom/twitter/util/config/",
            name = "<clinit>",
            filters = listOf(string("com.twitter.util.config.AuthorityConfig"), string(ORIGINAL_PACKAGE_NAME)),
        ),
        Fingerprint(
            definingClass = "Lcom/twitter/app/TwitterApplicationDelegate;",
            name = "<clinit>",
            filters = listOf(string(ORIGINAL_PACKAGE_NAME), string("Default authority is incorrect")),
        ),
        Fingerprint(
            definingClass = "Lcom/twitter/network/navigation/uri/",
            returnType = "Z",
            parameters = listOf("Landroid/net/Uri;"),
            filters = listOf(string(ORIGINAL_PACKAGE_NAME)),
        ),
        Fingerprint(
            definingClass = "Lcom/x/navigation/",
            returnType = "Z",
            filters = listOf(string(ORIGINAL_PACKAGE_NAME)),
        ),
        Fingerprint(
            definingClass = "Lcom/x/navigation/",
            returnType = "V",
            filters = listOf(string(ORIGINAL_PACKAGE_NAME)),
        ),
        Fingerprint(
            definingClass = "Lcom/x/subscriptions/",
            returnType = "Z",
            filters = listOf(string(ORIGINAL_PACKAGE_NAME)),
        ),
    )

@Suppress("unused")
val clonePatch =
    patch(
        name = "Clone",
        description = "Changes the package name and the app name, so the patched app can be installed alongside the original or another patched X.",
        default = false,
    ) {
        compatibleWith(COMPATIBILITY_X)

        val packageName by stringOption(
            key = "packageName",
            default = "com.twitter.android.legacy",
            title = "Package name",
            description = "A new package name for the patched app.",
            required = true,
        ) {
            it?.matches(Regex("^[a-z]\\w*(\\.[a-z]\\w*)+$")) == true
        }

        val appName by stringOption(
            key = "appName",
            default = "Twitter Legacy",
            title = "App name",
            description = "A new app name (label). Entering \"X\" will skip changing the app name.",
            required = true,
        )

        execute {
            val newPackageName = packageName!!

            installedPackageFingerprints.forEach { fingerprint ->
                val index =
                    fingerprint.instructionMatches
                        .first { it.instruction.getReference<StringReference>()?.string == ORIGINAL_PACKAGE_NAME }
                        .index
                fingerprint.method.apply {
                    val register = getInstruction<OneRegisterInstruction>(index).registerA
                    replaceInstruction(index, "const-string v$register, \"$newPackageName\"")
                }
            }

            // Links to the app's system settings.
            string("package:$ORIGINAL_PACKAGE_NAME").matchAllMethodIndicesForEach(requireMatches = false) { index ->
                val register = getInstruction<OneRegisterInstruction>(index).registerA
                replaceInstruction(index, "const-string v$register, \"package:$newPackageName\"")
            }
        }

        // Runs after the other patches, which add components and shortcuts with the original name.
        finalize {
            val newPackageName = packageName!!

            resourceXml("AndroidManifest.xml").use { document ->
                val manifest = document.root
                val application = manifest.elements("application").first()
                manifest.setAttribute("package", newPackageName)

                if (!appName.isNullOrEmpty() && appName != "X") {
                    application.setAttribute("android:label", appName!!)
                }

                application.elements("provider").forEach {
                    it.setAttribute(
                        "android:authorities",
                        it.attribute("android:authorities").orEmpty().replace(ORIGINAL_PACKAGE_NAME, newPackageName),
                    )
                }

                // Android refuses an app that declares a permission owned by another installed app.
                val usesPermissions = manifest.elements("uses-permission").toList()
                val components =
                    listOf("activity", "activity-alias", "service", "receiver", "provider")
                        .flatMap { application.elements(it).toList() }
                manifest.elements("permission").toList().forEach { permission ->
                    val oldName = permission.attribute("android:name").orEmpty()
                    val newName = oldName.replace(ORIGINAL_PACKAGE_NAME, newPackageName)
                    permission.setAttribute("android:name", newName)
                    usesPermissions
                        .filter { it.attribute("android:name") == oldName }
                        .forEach { it.setAttribute("android:name", newName) }
                    components
                        .filter { it.attribute("android:permission") == oldName }
                        .forEach { it.setAttribute("android:permission", newName) }
                }

                application
                    .elements("meta-data")
                    .firstOrNull { it.attribute("android:name") == "android.telephony.PROPERTY_SATELLITE_DATA_OPTIMIZED" }
                    ?.setAttribute("android:value", newPackageName)
            }

            resourceXml("res/values/strings.xml").use { strings ->
                val accountType = strings.resource("account_type")
                accountType.text = accountType.text.replace(ORIGINAL_PACKAGE_NAME, newPackageName)
            }

            resourceXml("res/xml/shortcuts.xml").use { shortcuts ->
                shortcuts
                    .elements("intent")
                    .filter { it.attribute("android:targetPackage") == ORIGINAL_PACKAGE_NAME }
                    .forEach { it.setAttribute("android:targetPackage", newPackageName) }
            }
        }
    }
