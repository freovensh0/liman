package dev.freovensh0.liman.ssh

import org.koin.core.module.Module
import org.koin.dsl.module

val sshModule: Module = module {
    single<SshService> { JschSshService(get()) }
}
