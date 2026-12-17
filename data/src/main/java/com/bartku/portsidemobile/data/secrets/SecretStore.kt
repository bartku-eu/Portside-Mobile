package com.bartku.portsidemobile.data.secrets

interface SecretStore {
    fun put(id: String, value: String)
    fun get(id: String): String?
    fun delete(id: String)
}
