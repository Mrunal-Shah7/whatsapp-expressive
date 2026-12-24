package com.xenostar.zapfast.feature.chats

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Where the chat list's rows are built, also while a chat is open (change 026); a test dispatcher in tests. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ChatsDispatcher

@Module
@InstallIn(SingletonComponent::class)
object ChatsModule {
    @Provides
    @ChatsDispatcher
    fun chatsDispatcher(): CoroutineDispatcher = Dispatchers.Default
}
