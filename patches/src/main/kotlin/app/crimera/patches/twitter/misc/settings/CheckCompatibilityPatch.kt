/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.twitter.misc.settings

import app.crimera.patches.twitter.utils.versionCheckPatch
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.patch

internal val checkCompatibilityPatch = patch(
    description = "Checks compatibility"
) {
    dependsOn(versionCheckPatch)

    execute {
        if (packageMetadata.versionName != "12.19.1-release.0") {
            throw PatchException(
                """

#####################################

These patches are only for the legacy Twitter app.

Only version 12.19.1-release.0 is supported. Version ${packageMetadata.versionName} is a NewX.

To patch NewX, use the Piko patches instead: https://github.com/crimera/piko

#####################################
"""
            )
        }
    }
}