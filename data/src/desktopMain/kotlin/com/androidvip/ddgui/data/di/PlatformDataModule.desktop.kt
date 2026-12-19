package com.androidvip.ddgui.data.di

import com.androidvip.ddgui.data.dd.LinuxDdRepository
import com.androidvip.ddgui.data.dd.LinuxProcessRunner
import com.androidvip.ddgui.data.dd.ProcessBuilderLinuxProcessRunner
import com.androidvip.ddgui.data.files.LinuxFileDataSource
import com.androidvip.ddgui.data.files.LinuxPlatformPaths
import com.androidvip.ddgui.data.files.RootFileDataSource
import com.androidvip.ddgui.data.settings.DataStoreSettingsRepository
import com.androidvip.ddgui.data.settings.createDesktopSettingsDataStore
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.files.PlatformPaths
import com.androidvip.ddgui.domain.settings.DestructiveOperationSettingsRepository
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.domain.settings.FilePickerSettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.module

internal actual val platformDataModule = module {
    single { createDesktopSettingsDataStore() }
    single<CoroutineDispatcher>(named(IO_DISPATCHER)) { Dispatchers.IO }
    single {
        DataStoreSettingsRepository(
            dataStore = get(),
            supportsNativePicker = true,
            defaultNativePickerEnabled = true
        )
    } binds arrayOf(
        DestructiveOperationSettingsRepository::class,
        DisclaimerRepository::class,
        FilePickerSettingsRepository::class
    )
    single<PlatformPaths> { LinuxPlatformPaths() }
    single<LinuxProcessRunner> { ProcessBuilderLinuxProcessRunner(get(named(IO_DISPATCHER))) }
    single<DdRepository> { LinuxDdRepository(get()) }
    single<RootFileDataSource> { LinuxFileDataSource() }
}
