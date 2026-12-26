package com.xenostar.zapfast.core.media

import com.xenostar.zapfast.core.media.voice.AndroidSoundFocus
import com.xenostar.zapfast.core.media.voice.AudioOut
import com.xenostar.zapfast.core.media.voice.EarRouter
import com.xenostar.zapfast.core.media.voice.EarpieceRouter
import com.xenostar.zapfast.core.media.voice.ExoAudioOut
import com.xenostar.zapfast.core.media.voice.ExoPreviewOut
import com.xenostar.zapfast.core.media.voice.MicPcmSource
import com.xenostar.zapfast.core.media.voice.PcmSource
import com.xenostar.zapfast.core.media.voice.PreviewOut
import com.xenostar.zapfast.core.media.voice.SoundFocus
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal interface MediaModule {
    @Binds
    fun preparer(preparer: AndroidMediaPreparer): MediaPreparer

    @Binds
    fun previews(previews: AndroidPreviewMaker): PreviewMaker

    @Binds
    fun audioOut(out: ExoAudioOut): AudioOut

    @Binds
    fun previewOut(out: ExoPreviewOut): PreviewOut

    @Binds
    fun soundFocus(focus: AndroidSoundFocus): SoundFocus

    @Binds
    fun earRouter(router: EarpieceRouter): EarRouter

    @Binds
    fun pcmSource(source: MicPcmSource): PcmSource
}
