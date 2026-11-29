package ph.mabinay.mabigo.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import ph.mabinay.mabigo.data.AddressResolver
import ph.mabinay.mabigo.data.AndroidAddressResolver
import ph.mabinay.mabigo.data.DefaultGuestRepository
import ph.mabinay.mabigo.data.DefaultRideRepository
import ph.mabinay.mabigo.data.GuestRepository
import ph.mabinay.mabigo.data.RideRepository

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds abstract fun bindGuestRepository(impl: DefaultGuestRepository): GuestRepository

    @Binds abstract fun bindRideRepository(impl: DefaultRideRepository): RideRepository

    @Binds abstract fun bindAddressResolver(impl: AndroidAddressResolver): AddressResolver
}
