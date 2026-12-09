package com.example.fitlog.core.model

import java.io.File
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class VaultId(val value: String)

@Serializable
data class Vault(
    val id: VaultId,
    val rootPath: String,
) {
    val name: String get() = File(rootPath).name
}
