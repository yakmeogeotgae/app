package app.yakmeogeotgae.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf

/** 인터넷이 이어져 있는지. 바뀔 때마다 값을 준다. iOS `NetworkMonitor`와 같다. */
interface NetworkMonitor {
    fun connections(): Flow<Boolean>
}

class SystemNetworkMonitor(
    private val context: Context,
) : NetworkMonitor {
    override fun connections(): Flow<Boolean> =
        callbackFlow {
            val manager = context.getSystemService(ConnectivityManager::class.java)
            trySend(manager.activeNetwork != null)
            // 기본 네트워크를 본다. 와이파이에서 셀룰러로 옮겨 가면 새 네트워크의 `onAvailable`만 온다.
            val callback =
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        trySend(true)
                    }

                    override fun onLost(network: Network) {
                        trySend(false)
                    }
                }
            manager.registerDefaultNetworkCallback(callback)
            awaitClose { manager.unregisterNetworkCallback(callback) }
        }.distinctUntilChanged()
}

/** 디버그 상황과 테스트용. `set`으로 정하기 전에는 `base`를 따른다. `base`가 없으면 이어진 것으로 본다. */
class SimulatedNetworkMonitor(
    private val base: NetworkMonitor? = null,
) : NetworkMonitor {
    private val override = MutableStateFlow<Boolean?>(null)

    override fun connections(): Flow<Boolean> =
        combine(base?.connections() ?: flowOf(true), override) { real, forced -> forced ?: real }.distinctUntilChanged()

    fun set(isConnected: Boolean) {
        override.value = isConnected
    }
}
