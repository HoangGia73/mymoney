package com.mymoney.app

import android.app.Application
import android.database.sqlite.SQLiteException
import android.util.Log
import com.mymoney.app.data.local.database.MyMoneyDatabase
import com.mymoney.app.data.local.seed.DatabaseSeed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MyMoneyApplication : Application() {
  private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onCreate() {
    super.onCreate()
    applicationScope.launch {
      try {
        DatabaseSeed.apply(MyMoneyDatabase.getInstance(this@MyMoneyApplication))
      } catch (cancelled: CancellationException) {
        throw cancelled
      } catch (_: SQLiteException) {
        Log.e("MyMoneyDatabase", "Local database initialization failed.")
      } catch (_: IllegalStateException) {
        Log.e("MyMoneyDatabase", "Local database initialization failed.")
      }
    }
  }
}
