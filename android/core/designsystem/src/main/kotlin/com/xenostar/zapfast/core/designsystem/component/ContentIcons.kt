package com.xenostar.zapfast.core.designsystem.component

import com.xenostar.zapfast.core.designsystem.generated.ZapIcon
import com.xenostar.zapfast.core.designsystem.generated.ZapIcons
import com.xenostar.zapfast.core.model.ContentKind

/**
 * The icon for a content kind (plan 015, "Content icons"), shared by the chat list's previews and the conversation's
 * labelled bubbles and quotes (change 016). A one-to-one table, not complex logic.
 */
@Suppress("CyclomaticComplexMethod")
fun contentIcon(kind: ContentKind): ZapIcon = when (kind) {
    ContentKind.Photo -> ZapIcons.PhotoCamera
    ContentKind.Video, ContentKind.VideoMessage, ContentKind.VideoCall -> ZapIcons.Videocam
    ContentKind.Gif -> ZapIcons.Movie
    ContentKind.VoiceMessage -> ZapIcons.Mic
    ContentKind.Audio -> ZapIcons.MusicNote
    ContentKind.Document -> ZapIcons.Description
    ContentKind.Sticker -> ZapIcons.StickyNote2
    ContentKind.Location -> ZapIcons.LocationOn
    ContentKind.Contact -> ZapIcons.Person
    ContentKind.Poll -> ZapIcons.Ballot
    ContentKind.Deleted -> ZapIcons.Block
    ContentKind.ViewOnce -> ZapIcons.Counter1
    ContentKind.VoiceCall -> ZapIcons.Call
    ContentKind.MissedVoiceCall, ContentKind.MissedVideoCall -> ZapIcons.CallMissed
}
