package com.xenostar.zapfast.service

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class ServiceModule {
    @Binds
    abstract fun networkMonitor(monitor: AndroidNetworkMonitor): NetworkMonitor

    @Binds
    abstract fun appVisibility(visibility: ProcessAppVisibility): AppVisibility
}
