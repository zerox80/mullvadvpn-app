package net.mullvad.mullvadvpn.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.android.BroadcastReceiverKey
import net.mullvad.mullvadvpn.lib.repository.TunnelPauseRepository
import net.mullvad.mullvadvpn.receiver.util.goAsync

@BroadcastReceiverKey
@ContributesIntoMap(AppScope::class, binding<BroadcastReceiver>())
class TunnelPauseBootCompletedReceiver(private val tunnelPauseRepository: TunnelPauseRepository) :
    BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED) {
            Logger.d("Rescheduling pause alarm from TunnelPauseBootCompletedReceiver")
            goAsync { tunnelPauseRepository.rescheduleAlarm() }
        }
    }
}
