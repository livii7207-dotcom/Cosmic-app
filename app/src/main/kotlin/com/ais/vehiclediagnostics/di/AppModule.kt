package com.ais.vehiclediagnostics.di

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import com.ais.vehiclediagnostics.BuildConfig
import com.ais.vehiclediagnostics.data.ai.GeminiApiService
import com.ais.vehiclediagnostics.data.local.LocalStore
import com.ais.vehiclediagnostics.data.obd.ActiveOBDManager
import com.ais.vehiclediagnostics.data.obd.OBDRepository
import com.ais.vehiclediagnostics.data.power.CosmicWakeLock
import com.ais.vehiclediagnostics.data.security.OBDConnection
import com.ais.vehiclediagnostics.data.trips.TripTracker
import com.ais.vehiclediagnostics.data.voice.VoiceManager
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindOBDConnection(obdRepository: OBDRepository): OBDConnection

    companion object {

    @Provides
    @Singleton
    fun provideBluetoothAdapter(@ApplicationContext context: Context): BluetoothAdapter? {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val loggingInterceptor = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG)
                HttpLoggingInterceptor.Level.BODY
            else
                HttpLoggingInterceptor.Level.NONE
        }

        return OkHttpClient.Builder()
            .addInterceptor(loggingInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BuildConfig.AI_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideGeminiApiService(retrofit: Retrofit): GeminiApiService {
        return retrofit.create(GeminiApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideVoiceManager(
        @ApplicationContext context: Context,
        localStore: com.ais.vehiclediagnostics.data.local.LocalStore
    ): VoiceManager {
        return VoiceManager(context, localStore)
    }

    /** Local-only storage for profiles, trips, saved keys and gas price. */
    @Provides
    @Singleton
    fun provideLocalStore(@ApplicationContext context: Context): LocalStore {
        return LocalStore(context)
    }

    /** Automatic trip recorder — started once from the Application. */
    @Provides
    @Singleton
    fun provideTripTracker(
        obdRepository: OBDRepository,
        activeOBDManager: ActiveOBDManager,
        localStore: LocalStore,
        wakeLock: CosmicWakeLock
    ): TripTracker {
        return TripTracker(obdRepository, activeOBDManager, localStore, wakeLock)
    }
    }
}
