package maestro.cli.session

import maestro.cli.db.KeyValueStore
import maestro.device.Platform
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

object SessionStore {

    private val keyValueStore by lazy {
        KeyValueStore(
            dbFile = Paths.get(System.getProperty("user.home"), ".maestro", "sessions").toFile()
                .also { it.parentFile.mkdirs() })
    }

    private val portUsageStore by lazy {
        KeyValueStore(
            dbFile = Paths.get(System.getProperty("user.home"), ".maestro", "ports").toFile()
                .also { it.parentFile.mkdirs() })
    }

    fun heartbeat(sessionId: String, platform: Platform) {
        synchronized(keyValueStore) {
            keyValueStore.set(
                key = key(sessionId, platform),
                value = System.currentTimeMillis().toString(),
            )

            pruneInactiveSessions(sessionId)
        }
    }

    fun storePort(sessionId: String, port: Int? = 7001) {
        synchronized(portUsageStore) {
            portUsageStore.set(
                key = sessionId,
                value = "$port",
            )
        }
    }

    private fun pruneInactiveSessions(sessionId: String) {
        keyValueStore.keys().forEach { key ->
                val lastHeartbeat = keyValueStore.get(key)?.toLongOrNull()
                if (lastHeartbeat != null && System.currentTimeMillis() - lastHeartbeat >= TimeUnit.SECONDS.toMillis(21)) {
                    keyValueStore.delete(key)
                    portUsageStore.delete(key = sessionId)
                }
            }
    }

    fun delete(sessionId: String, platform: Platform) {
        synchronized(keyValueStore) {
            keyValueStore.delete(
                key(sessionId, platform)
            )
        }
    }

    fun activeSessions(): List<String> {
        synchronized(keyValueStore) {
            return keyValueStore.keys().filter { key ->
                    val lastHeartbeat = keyValueStore.get(key)?.toLongOrNull()
                    lastHeartbeat != null && System.currentTimeMillis() - lastHeartbeat < TimeUnit.SECONDS.toMillis(21)
                }
        }
    }

    fun activePorts(): List<String?> {
        synchronized(portUsageStore) {
            return portUsageStore.keys().map { key ->
                    portUsageStore.get(key)
                }
        }
    }

    fun hasActiveSessions(
        sessionId: String, platform: Platform
    ): Boolean {
        synchronized(keyValueStore) {
            return activeSessions().any { it != key(sessionId, platform) }
        }
    }

    fun isPortInUse(
        port: Int?,
    ): Boolean {
        synchronized(portUsageStore) {
            return activePorts().any { it?.toInt() == port }
        }
    }


    private fun key(sessionId: String, platform: Platform): String {
        return "${platform}_$sessionId"
    }
}