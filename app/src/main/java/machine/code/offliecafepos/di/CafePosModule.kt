package machine.code.offliecafepos.di

import android.content.Context
import androidx.room.Room
import com.devsstream.terminal.LegacyCardTerminal
import dagger.Module
import dagger.Provides
import javax.inject.Singleton
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import machine.code.offliecafepos.core.time.ServerClock
import machine.code.offliecafepos.data.local.CafePosDatabase
import machine.code.offliecafepos.data.remote.FakeServerApi
import machine.code.offliecafepos.data.repository.CardPaymentRepository
import machine.code.offliecafepos.data.repository.CompletedOrderRepository
import machine.code.offliecafepos.data.sync.OrderSyncScheduler
import machine.code.offliecafepos.feature.api.CatalogApi
import machine.code.offliecafepos.payment.CardTerminalGateway

@Module
@InstallIn(SingletonComponent::class)
object CafePosModule {
    @Provides
    @Singleton
    fun provideServerClock(): ServerClock = ServerClock()

    @Provides
    @Singleton
    fun provideFakeServerApi(serverClock: ServerClock): FakeServerApi = FakeServerApi(serverClock)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): CafePosDatabase = Room.databaseBuilder(
        context, CafePosDatabase::class.java, "cafe-pos.db"
    ).build()

    @Provides
    @Singleton
    fun provideLegacyCardTerminal(): LegacyCardTerminal = LegacyCardTerminal()

    @Provides
    @Singleton
    fun provideCardTerminalGateway(
        terminal: LegacyCardTerminal
    ): CardTerminalGateway = CardTerminalGateway(terminal)

    @Provides
    @Singleton
    fun provideCardPaymentRepository(
        database: CafePosDatabase, terminal: CardTerminalGateway
    ): CardPaymentRepository = CardPaymentRepository(database, terminal)

    @Provides
    @Singleton
    fun provideCompletedOrderRepository(
        database: CafePosDatabase
    ): CompletedOrderRepository = CompletedOrderRepository(database)

    @Provides
    @Singleton
    fun provideOrderSyncScheduler(
        @ApplicationContext context: Context
    ): OrderSyncScheduler = OrderSyncScheduler(context)

    @Provides
    fun provideCatalogApi(fakeServerApi: FakeServerApi): CatalogApi = fakeServerApi
}