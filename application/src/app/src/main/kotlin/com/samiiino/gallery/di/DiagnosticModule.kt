package com.samiiino.gallery.di

import android.content.Context
import com.samiiino.gallery.BuildConfig
import com.samiiino.gallery.diagnostics.DiagnosticApplicationFacts
import com.samiiino.gallery.diagnostics.DiagnosticCapability
import com.samiiino.gallery.diagnostics.DiagnosticIdGenerator
import com.samiiino.gallery.diagnostics.DiagnosticSink
import com.samiiino.gallery.diagnostics.DiagnosticShareValidator
import com.samiiino.gallery.diagnostics.DiagnosticStore
import com.samiiino.gallery.diagnostics.ProcessSummaryController
import com.samiiino.gallery.diagnostics.createDiagnosticCapability
import com.samiiino.gallery.diagnostics.createDiagnosticIdGenerator
import com.samiiino.gallery.diagnostics.createDiagnosticShareValidator
import com.samiiino.gallery.diagnostics.createProcessSummaryController
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DiagnosticIo

@Module
@InstallIn(SingletonComponent::class)
object DiagnosticModule {
    @Provides
    @Singleton
    @ApplicationScope
    fun applicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @DiagnosticIo
    fun diagnosticIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    fun diagnosticApplicationFacts(): DiagnosticApplicationFacts = DiagnosticApplicationFacts(
        applicationId = BuildConfig.APPLICATION_ID,
        versionName = BuildConfig.VERSION_NAME,
        buildType = BuildConfig.BUILD_TYPE,
        mirrorToLogcat = BuildConfig.DEBUG,
        collectBenchmarkCounts = BuildConfig.BUILD_TYPE == "benchmark",
    )

    @Provides
    @Singleton
    fun diagnosticCapability(
        @ApplicationContext context: Context,
        @ApplicationScope applicationScope: CoroutineScope,
        @DiagnosticIo ioDispatcher: CoroutineDispatcher,
        applicationFacts: DiagnosticApplicationFacts,
        idGenerator: DiagnosticIdGenerator,
    ): DiagnosticCapability = createDiagnosticCapability(
        context = context,
        processScope = applicationScope,
        ioDispatcher = ioDispatcher,
        applicationFacts = applicationFacts,
        idGenerator = idGenerator,
    )

    @Provides
    @Singleton
    fun processSummaryController(
        @ApplicationContext context: Context,
        @DiagnosticIo ioDispatcher: CoroutineDispatcher,
        idGenerator: DiagnosticIdGenerator,
    ): ProcessSummaryController = createProcessSummaryController(context, ioDispatcher, idGenerator)

    @Provides
    @Singleton
    fun diagnosticShareValidator(
        @ApplicationContext context: Context,
        @DiagnosticIo ioDispatcher: CoroutineDispatcher,
        idGenerator: DiagnosticIdGenerator,
        capability: DiagnosticCapability,
    ): DiagnosticShareValidator = createDiagnosticShareValidator(
        context,
        ioDispatcher,
        idGenerator,
        capability,
    )

    @Provides
    fun diagnosticSink(capability: DiagnosticCapability): DiagnosticSink = capability

    @Provides
    fun diagnosticStore(capability: DiagnosticCapability): DiagnosticStore = capability

    @Provides
    @Singleton
    fun diagnosticIdGenerator(): DiagnosticIdGenerator = createDiagnosticIdGenerator()
}
