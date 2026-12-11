package com.example.hybridai.di

import com.example.hybridai.data.CloudProvider
import com.example.hybridai.data.DataStorePrivacyLog
import com.example.hybridai.data.OnDeviceProvider
import com.example.hybridai.data.PrivacyPreferences
import com.example.hybridai.domain.CloudAi
import com.example.hybridai.domain.OnDeviceAi
import com.example.hybridai.domain.OnDeviceModelManager
import com.example.hybridai.domain.PrivacyLog
import com.example.hybridai.domain.PrivacyPolicyStore
import com.example.hybridai.domain.PromptClassifier
import com.example.hybridai.domain.SensitivityClassifier
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindPrivacyLog(impl: DataStorePrivacyLog): PrivacyLog

    @Binds
    @Singleton
    abstract fun bindPrivacyPolicyStore(impl: PrivacyPreferences): PrivacyPolicyStore

    @Binds
    @Singleton
    abstract fun bindOnDeviceModelManager(impl: OnDeviceProvider): OnDeviceModelManager

    @Binds
    @Singleton
    abstract fun bindPromptClassifier(impl: SensitivityClassifier): PromptClassifier

    companion object {
        @Provides
        @Singleton
        fun provideOnDeviceAi(provider: OnDeviceProvider): OnDeviceAi = OnDeviceAi(provider)

        @Provides
        @Singleton
        fun provideCloudAi(provider: CloudProvider): CloudAi = CloudAi(provider)
    }
}
