@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.xenostar.zapfast.core.designsystem.component

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.xenostar.zapfast.core.designsystem.theme.ZapTheme

/**
 * The scopes a shared element needs (change 016): the shell's [shared] transition and the navigation entry's
 * [animated] content. The shell builds one per entry; this module does not see the navigation library.
 */
class ZapSharedTransition(val shared: SharedTransitionScope, val animated: AnimatedContentScope)

val LocalZapSharedTransition = staticCompositionLocalOf<ZapSharedTransition?> { null }

/**
 * Moves an avatar between screens that use the same [key] (DESIGN §7: the chat row's avatar into the conversation's
 * top bar). Nothing under reduced motion, or outside a shell that provides [LocalZapSharedTransition].
 */
@Composable
fun Modifier.sharedAvatar(key: String): Modifier {
    val transition = LocalZapSharedTransition.current
    if (transition == null || ZapTheme.state.reduceMotion) return this
    return with(transition.shared) {
        this@sharedAvatar.sharedElement(rememberSharedContentState(key), transition.animated)
    }
}

/**
 * Moves a photo or video between its bubble and the viewer (DESIGN §7, change 019), as [sharedAvatar] moves an avatar.
 * The bounds move and the content fades, since the bubble crops and the viewer fits.
 */
@Composable
fun Modifier.sharedMedia(key: String): Modifier {
    val transition = LocalZapSharedTransition.current
    if (transition == null || ZapTheme.state.reduceMotion) return this
    return with(transition.shared) {
        this@sharedMedia.sharedBounds(rememberSharedContentState(key), transition.animated)
    }
}
