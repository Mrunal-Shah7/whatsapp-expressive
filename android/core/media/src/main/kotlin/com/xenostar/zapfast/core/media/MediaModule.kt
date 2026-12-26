package com.xenostar.zapfast.core.media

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
}
