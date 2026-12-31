/*
 * Copyright (C) 2026 piko <https://github.com/crimera/piko>
 *
 * See the included NOTICE file for GPLv3 §7(b) terms that apply to this code.
 */

package app.crimera.patches.twitter.misc.haptic

import app.crimera.patches.twitter.utils.Constants.COMPATIBILITY_X
import app.crimera.patches.twitter.utils.Constants.UTILS_DESCRIPTOR
import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.patch

private object InlineActionBarClickFingerprint : Fingerprint(
    definingClass = "Lcom/twitter/ui/tweet/inlineactions/InlineActionBar;",
    name = "e",
    returnType = "V",
    parameters =
        listOf(
            "Lcom/twitter/model/core/y;",
            "Lcom/twitter/tweet/action/api/b\$a;",
            "Lcom/twitter/tweet/action/api/k;",
        ),
)

@Suppress("unused")
val actionHapticPatch =
    patch(
        name = "Haptic feedback on like, repost and bookmark",
        description = "Restores the haptic response when liking, reposting or bookmarking a post.",
    ) {
        compatibleWith(COMPATIBILITY_X)
        category("Old patches")

        execute {
            InlineActionBarClickFingerprint.method.addInstruction(
                0,
                "invoke-static {p0, p1}, $UTILS_DESCRIPTOR;->performActionHaptic(Landroid/view/View;Ljava/lang/Object;)V",
            )
        }
    }
