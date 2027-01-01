package vip.sowhat.tilo.core.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import vip.sowhat.tilo.core.data.net.AuthApi
import vip.sowhat.tilo.core.data.session.SessionManager
import vip.sowhat.tilo.core.data.session.TokenStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SessionModule {

    @Provides
    @Singleton
    fun provideSessionManager(
        api: AuthApi,
        tokenStore: TokenStore,
    ): SessionManager = SessionManager(api, tokenStore)
}
