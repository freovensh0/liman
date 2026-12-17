package dev.freovensh0.liman.di

import dev.freovensh0.liman.data.local.DatabaseProvider
import dev.freovensh0.liman.data.local.LimanDatabase
import dev.freovensh0.liman.data.repository.DeviceRepository
import dev.freovensh0.liman.data.repository.SettingsRepository
import dev.freovensh0.liman.data.repository.TransferRepository
import dev.freovensh0.liman.presentation.adddevice.AddDeviceViewModel
import dev.freovensh0.liman.presentation.detail.DeviceDetailViewModel
import dev.freovensh0.liman.presentation.devices.DevicesViewModel
import dev.freovensh0.liman.presentation.lock.LockViewModel
import dev.freovensh0.liman.presentation.settings.SettingsViewModel
import dev.freovensh0.liman.presentation.share.ShareViewModel
import dev.freovensh0.liman.presentation.ssh.SftpViewModel
import dev.freovensh0.liman.presentation.ssh.SshTerminalViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val sharedModule: Module = module {
    single<LimanDatabase> { get<DatabaseProvider>().build() }
    single { DeviceRepository(get<LimanDatabase>().deviceDao()) }
    single { TransferRepository(get<LimanDatabase>().transferDao()) }
    single { SettingsRepository(get<LimanDatabase>().settingDao()) }
    viewModel { DevicesViewModel(get(), get(), get()) }
    viewModel { LockViewModel(get()) }
    viewModel { SettingsViewModel(get()) }
    viewModel { ShareViewModel(get(), get()) }
    viewModel { AddDeviceViewModel(get(), get()) }
    viewModel { (deviceId: String) -> DeviceDetailViewModel(deviceId, get(), get(), get()) }
    viewModel { (deviceId: String) -> SshTerminalViewModel(deviceId, get(), get(), get()) }
    viewModel { (deviceId: String) -> SftpViewModel(deviceId, get(), get()) }
}
