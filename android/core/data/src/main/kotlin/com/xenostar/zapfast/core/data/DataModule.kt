package com.xenostar.zapfast.core.data

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    abstract fun linkRepository(repository: DefaultLinkRepository): LinkRepository

    @Binds
    abstract fun linkedStore(store: DataStoreLinkedStore): LinkedStore
}
