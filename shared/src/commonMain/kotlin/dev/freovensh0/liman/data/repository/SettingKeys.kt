package dev.freovensh0.liman.data.repository

object SettingKeys {
    const val LOCK_ENABLED = "lock.enabled"
    const val LOCK_PIN_HASH = "lock.pin_hash"

    fun sshAuthType(deviceId: String): String = "ssh.auth.$deviceId.type"
    fun sshKeyPath(deviceId: String): String = "ssh.auth.$deviceId.key_path"
    fun sshKeyPassphrase(deviceId: String): String = "ssh.auth.$deviceId.key_passphrase"
    fun sshPassword(deviceId: String): String = "ssh.auth.$deviceId.password"
}
