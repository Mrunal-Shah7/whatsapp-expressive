package com.xenostar.zapfast.core.data

import com.xenostar.zapfast.core.data.media.DefaultMediaRepository
import com.xenostar.zapfast.core.data.media.FileHandover
import com.xenostar.zapfast.core.data.media.FileOpener
import com.xenostar.zapfast.core.data.media.FileSharer
import com.xenostar.zapfast.core.data.media.MediaDispatcher
import com.xenostar.zapfast.core.data.media.MediaRepository
import com.xenostar.zapfast.core.data.media.MediaSaver
import com.xenostar.zapfast.core.data.media.MediaStoreSaver
import com.xenostar.zapfast.core.data.network.AndroidNetworkMonitor
import com.xenostar.zapfast.core.data.network.NetworkMonitor
import com.xenostar.zapfast.core.data.share.DefaultPickerRows
import com.xenostar.zapfast.core.data.share.PickerRows
import com.xenostar.zapfast.core.data.upload.AndroidCameraFiles
import com.xenostar.zapfast.core.data.upload.AndroidPickedFiles
import com.xenostar.zapfast.core.data.upload.AndroidUploadSources
import com.xenostar.zapfast.core.data.upload.CameraFiles
import com.xenostar.zapfast.core.data.upload.DataStoreSendQualityStore
import com.xenostar.zapfast.core.data.upload.DefaultSendDrafts
import com.xenostar.zapfast.core.data.upload.PickedFiles
import com.xenostar.zapfast.core.data.upload.SendDrafts
import com.xenostar.zapfast.core.data.upload.SendQualityStore
import com.xenostar.zapfast.core.data.upload.UploadDispatcher
import com.xenostar.zapfast.core.data.upload.UploadQueue
import com.xenostar.zapfast.core.data.upload.UploadRepository
import com.xenostar.zapfast.core.data.upload.UploadSources
import com.xenostar.zapfast.core.data.voice.DefaultVoiceDrafts
import com.xenostar.zapfast.core.data.voice.DefaultVoiceNotes
import com.xenostar.zapfast.core.data.voice.DefaultVoicePlayer
import com.xenostar.zapfast.core.data.voice.DefaultVoicePreview
import com.xenostar.zapfast.core.data.voice.DefaultVoiceRecorder
import com.xenostar.zapfast.core.data.voice.PlayerDispatcher
import com.xenostar.zapfast.core.data.voice.VoiceDispatcher
import com.xenostar.zapfast.core.data.voice.VoiceDrafts
import com.xenostar.zapfast.core.data.voice.VoiceNotes
import com.xenostar.zapfast.core.data.voice.VoicePlayer
import com.xenostar.zapfast.core.data.voice.VoicePreview
import com.xenostar.zapfast.core.data.voice.VoiceRecorder
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

// One binding for each repository and store.
@Suppress("TooManyFunctions")
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    abstract fun linkRepository(repository: DefaultLinkRepository): LinkRepository

    @Binds
    abstract fun linkedStore(store: DataStoreLinkedStore): LinkedStore

    @Binds
    abstract fun acknowledgmentStore(store: DataStoreAcknowledgmentStore): AcknowledgmentStore

    @Binds
    abstract fun networkMonitor(monitor: AndroidNetworkMonitor): NetworkMonitor

    @Binds
    abstract fun chatRepository(repository: DefaultChatRepository): ChatRepository

    @Binds
    abstract fun conversationRepository(repository: DefaultConversationRepository): ConversationRepository

    @Binds
    abstract fun mediaRepository(repository: DefaultMediaRepository): MediaRepository

    @Binds
    abstract fun appForeground(foreground: ProcessAppForeground): AppForeground

    @Binds
    abstract fun fileOpener(handover: FileHandover): FileOpener

    @Binds
    abstract fun fileSharer(handover: FileHandover): FileSharer

    @Binds
    abstract fun mediaSaver(saver: MediaStoreSaver): MediaSaver

    @Binds
    abstract fun composerRepository(repository: DefaultComposerRepository): ComposerRepository

    @Binds
    abstract fun messageActionsRepository(repository: DefaultMessageActionsRepository): MessageActionsRepository

    @Binds
    abstract fun textClipboard(clipboard: AndroidTextClipboard): TextClipboard

    @Binds
    abstract fun forwardRepository(repository: DefaultForwardRepository): ForwardRepository

    @Binds
    abstract fun pinRepository(repository: DefaultPinRepository): PinRepository

    @Binds
    abstract fun receiptsRepository(repository: DefaultReceiptsRepository): ReceiptsRepository

    @Binds
    abstract fun pickerRows(rows: DefaultPickerRows): PickerRows

    @Binds
    abstract fun uploadRepository(queue: UploadQueue): UploadRepository

    @Binds
    abstract fun uploadSources(sources: AndroidUploadSources): UploadSources

    @Binds
    abstract fun sendDrafts(drafts: DefaultSendDrafts): SendDrafts

    @Binds
    abstract fun pickedFiles(files: AndroidPickedFiles): PickedFiles

    @Binds
    abstract fun cameraFiles(files: AndroidCameraFiles): CameraFiles

    @Binds
    abstract fun sendQualityStore(store: DataStoreSendQualityStore): SendQualityStore

    @Binds
    abstract fun voiceDrafts(drafts: DefaultVoiceDrafts): VoiceDrafts

    @Binds
    abstract fun voiceRecorder(recorder: DefaultVoiceRecorder): VoiceRecorder

    @Binds
    abstract fun voicePreview(preview: DefaultVoicePreview): VoicePreview

    @Binds
    abstract fun voiceNotes(notes: DefaultVoiceNotes): VoiceNotes

    @Binds
    abstract fun voicePlayer(player: DefaultVoicePlayer): VoicePlayer

    companion object {
        /** UTC instants; the zone is read separately, each time (spec 015, "Time"). */
        @Provides
        fun clock(): Clock = Clock.systemUTC()

        @Provides
        fun zoneProvider(): ZoneProvider = ZoneProvider { ZoneId.systemDefault() }

        @Provides
        @Singleton
        @TypingDispatcher
        fun typingDispatcher(): CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

        @Provides
        @Singleton
        @ConversationDispatcher
        fun conversationDispatcher(): CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

        @Provides
        @Singleton
        @MediaDispatcher
        fun mediaDispatcher(): CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

        @Provides
        @Singleton
        @UploadDispatcher
        fun uploadDispatcher(): CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

        /** For files and the microphone, which wait. */
        @Provides
        @Singleton
        @VoiceDispatcher
        fun voiceDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        @Singleton
        @PlayerDispatcher
        fun playerDispatcher(): CoroutineDispatcher = Dispatchers.Main.immediate
    }
}
