package vip.sowhat.tilo.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import vip.sowhat.tilo.core.data.session.DataStoreTokenStore
import vip.sowhat.tilo.core.data.session.KeystoreCipher
import vip.sowhat.tilo.core.data.session.TokenStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    @Provides
    @Singleton
    fun provideTokenDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("tilo_tokens") },
    )

    @Provides
    @Singleton
    fun provideKeystoreCipher(): KeystoreCipher = KeystoreCipher()

    @Provides
    @Singleton
    fun provideTokenStore(
        dataStore: DataStore<Preferences>,
        cipher: KeystoreCipher,
    ): TokenStore = DataStoreTokenStore(dataStore, cipher)
}
