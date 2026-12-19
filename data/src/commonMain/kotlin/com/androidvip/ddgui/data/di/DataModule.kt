package com.androidvip.ddgui.data.di

import com.androidvip.ddgui.data.files.RootFileRepositoryImpl
import com.androidvip.ddgui.domain.files.RootFileRepository
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal const val IO_DISPATCHER = "ioDispatcher"

internal expect val platformDataModule: Module

val dataModule = module {
    includes(platformDataModule)
    single<RootFileRepository> {
        RootFileRepositoryImpl(get(), get(named(IO_DISPATCHER)))
    }
}
