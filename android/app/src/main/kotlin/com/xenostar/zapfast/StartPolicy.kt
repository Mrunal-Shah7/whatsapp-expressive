package com.xenostar.zapfast

import android.content.Context
import com.xenostar.zapfast.core.data.ConnectionStarter
import com.xenostar.zapfast.service.ConnectionServiceStarter
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

/** Whether opening the screen starts the connection service (spec 007, AC-1): after the acknowledgment, or linked. */
fun shouldStartService(acknowledged: Boolean, linked: Boolean): Boolean = acknowledged || linked

/** Welcome's "Get started" starts the service as the screen does (change 007). */
class ServiceConnectionStarter
@Inject
constructor(@param:ApplicationContext private val context: Context) :
    ConnectionStarter {
    override fun startForScreen() {
        ConnectionServiceStarter.start(context, ConnectionServiceStarter.ACTION_SCREEN)
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {
    @Binds
    abstract fun connectionStarter(starter: ServiceConnectionStarter): ConnectionStarter
}
