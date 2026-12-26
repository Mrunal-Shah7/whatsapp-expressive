package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.data.voice.VoiceDrafts
import com.xenostar.zapfast.core.data.voice.VoiceNotes
import com.xenostar.zapfast.core.data.voice.VoicePlayer
import com.xenostar.zapfast.core.data.voice.VoicePreview
import com.xenostar.zapfast.core.data.voice.VoiceRecorder
import javax.inject.Inject

/** What a chat needs to play and record (change 029). */
@Suppress("LongParameterList")
class VoiceParts
@Inject
constructor(
    val player: VoicePlayer,
    val recorder: VoiceRecorder,
    val preview: VoicePreview,
    val notes: VoiceNotes,
    val drafts: VoiceDrafts,
    val requests: OpenRequests,
    val sound: AppSound,
    val media: MediaRepository,
    val chats: ChatRepository
)
