package ua.ovdp.tracker

import android.app.Application
import ua.ovdp.tracker.data.backup.BackupManager
import ua.ovdp.tracker.data.local.OvdpDatabase
import ua.ovdp.tracker.data.remote.NbuApiService
import ua.ovdp.tracker.data.repository.OvdpRepository
import ua.ovdp.tracker.data.security.PinManager

class OvdpApplication : Application() {
    val database by lazy { OvdpDatabase.getInstance(this) }
    val nbuApiService by lazy { NbuApiService() }
    val repository by lazy { OvdpRepository(database.ovdpDao(), nbuApiService) }
    val backupManager by lazy { BackupManager(this, database.ovdpDao()) }
    val pinManager by lazy { PinManager(this) }
}
