package dev.freovensh0.liman.companion

import org.koin.core.module.Module
import org.koin.dsl.module

val companionModule: Module = module {
    single { CompanionClient() }
    single<CompanionController> {
        CompanionControllerImpl(
            deviceRepository = get(),
            transferRepository = get(),
            settingsRepository = get(),
            clipboardAccess = get(),
            fileStore = get(),
            platformInfo = get(),
            client = get(),
        )
    }
}
