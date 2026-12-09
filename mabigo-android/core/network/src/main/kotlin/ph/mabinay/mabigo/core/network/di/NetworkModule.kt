package ph.mabinay.mabigo.core.network.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import ph.mabinay.mabigo.core.model.MabiGoEnvironment
import ph.mabinay.mabigo.core.network.MabiGoApi
import ph.mabinay.mabigo.core.network.interceptor.AuthInterceptor
import ph.mabinay.mabigo.core.network.interceptor.DefaultHeadersInterceptor
import ph.mabinay.mabigo.core.network.interceptor.IdempotentRetryInterceptor
import ph.mabinay.mabigo.core.network.interceptor.UpdateRequiredInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    const val TIMEOUT_SECONDS = 15L

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
        isLenient = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(
        env: MabiGoEnvironment,
        headers: DefaultHeadersInterceptor,
        auth: AuthInterceptor,
        update: UpdateRequiredInterceptor,
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .addInterceptor(headers)
        .addInterceptor(auth)
        .addInterceptor(update)
        .addInterceptor(IdempotentRetryInterceptor())
        .apply {
            if (env.isDebug) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Authorization")
                    },
                )
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(env: MabiGoEnvironment, client: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(env.apiBaseUrl)
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideMabiGoApi(retrofit: Retrofit): MabiGoApi = retrofit.create(MabiGoApi::class.java)
}
