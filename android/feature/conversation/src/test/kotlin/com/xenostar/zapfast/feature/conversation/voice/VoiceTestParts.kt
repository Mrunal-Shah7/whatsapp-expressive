package com.xenostar.zapfast.feature.conversation.voice

import com.xenostar.zapfast.core.data.ChatRepository
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.voice.AppSound
import com.xenostar.zapfast.core.data.voice.OpenRequests
import com.xenostar.zapfast.core.testing.FakeChatRepository
import com.xenostar.zapfast.core.testing.FakeMediaRepository
import com.xenostar.zapfast.core.testing.FakeVoiceDrafts
import com.xenostar.zapfast.core.testing.FakeVoiceNotes
import com.xenostar.zapfast.core.testing.FakeVoicePlayer
import com.xenostar.zapfast.core.testing.FakeVoicePreview
import com.xenostar.zapfast.core.testing.FakeVoiceRecorder

/** Fakes for whatever a test does not look at. */
@Suppress("LongParameterList")
internal fun voiceParts(
    player: FakeVoicePlayer = FakeVoicePlayer(),
    recorder: FakeVoiceRecorder = FakeVoiceRecorder(),
    preview: FakeVoicePreview = FakeVoicePreview(),
    notes: FakeVoiceNotes = FakeVoiceNotes(recorder),
    requests: OpenRequests = OpenRequests(),
    sound: AppSound = AppSound(),
    media: MediaRepository = FakeMediaRepository(),
    chats: ChatRepository = FakeChatRepository()
) = VoiceParts(player, recorder, preview, notes, FakeVoiceDrafts(), requests, sound, media, chats)
