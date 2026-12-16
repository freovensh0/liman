package dev.freovensh0.liman.di

import dev.freovensh0.liman.data.local.DatabaseProvider
import dev.freovensh0.liman.data.local.LimanDatabase
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import dev.freovensh0.liman.presentation.adddevice.AddDeviceViewModel
import dev.freovensh0.liman.presentation.detail.DeviceDetailViewModel
import dev.freovensh0.liman.presentation.devices.DevicesViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val sharedModule: Module = module {
    single<LimanDatabase> { get<DatabaseProvider>().build() }
    single { DeviceRepository(get<LimanDatabase>().deviceDao()) }
    single { TransferRepository(get<LimanDatabase>().transferDao()) }
    single { SettingsRepository(get<LimanDatabase>().settingDao()) }
    viewModel { DevicesViewModel(get(), get(), get()) }
    viewModel { AddDeviceViewModel(get(), get()) }
    viewModel { (deviceId: String) -> DeviceDetailViewModel(deviceId, get(), get(), get()) }
}
