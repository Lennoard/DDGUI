package com.androidvip.ddgui.data.di

import com.androidvip.ddgui.data.dd.LibsuRootShellDataSource
import com.androidvip.ddgui.data.dd.RootShellDataSource
import com.androidvip.ddgui.data.dd.ShellDdRepository
import com.androidvip.ddgui.data.files.AndroidPlatformPaths
import com.androidvip.ddgui.data.files.RootFileDataSource
import com.androidvip.ddgui.data.files.SuFileDataSource
import com.androidvip.ddgui.data.settings.DataStoreSettingsRepository
import com.androidvip.ddgui.data.settings.createAndroidSettingsDataStore
import com.androidvip.ddgui.domain.dd.DdRepository
import com.androidvip.ddgui.domain.files.PlatformPaths
import com.androidvip.ddgui.domain.settings.DestructiveOperationSettingsRepository
import com.androidvip.ddgui.domain.settings.DisclaimerRepository
import com.androidvip.ddgui.domain.settings.FilePickerSettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.module

internal actual val platformDataModule = module {
    single { createAndroidSettingsDataStore(androidContext()) }
    single<CoroutineDispatcher>(named(IO_DISPATCHER)) { Dispatchers.IO }
    single {
        DataStoreSettingsRepository(
            dataStore = get(),
            supportsNativePicker = false,
            defaultNativePickerEnabled = false
        )
    } binds arrayOf(
        DestructiveOperationSettingsRepository::class,
        DisclaimerRepository::class,
        FilePickerSettingsRepository::class
    )
    single<PlatformPaths> { AndroidPlatformPaths() }
    single<RootShellDataSource> { LibsuRootShellDataSource(get(named(IO_DISPATCHER))) }
    single<DdRepository> { ShellDdRepository(get()) }
    single<RootFileDataSource> { SuFileDataSource() }
}
