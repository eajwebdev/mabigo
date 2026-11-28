package ph.mabinay.mabigo.core.realtime.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ph.mabinay.mabigo.core.realtime.PusherRealtimeClient
import ph.mabinay.mabigo.core.realtime.RealtimeClient

@Module
@InstallIn(SingletonComponent::class)
abstract class RealtimeModule {
    @Binds
    abstract fun bindRealtimeClient(impl: PusherRealtimeClient): RealtimeClient
}
