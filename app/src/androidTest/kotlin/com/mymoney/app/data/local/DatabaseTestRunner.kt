package com.mymoney.app.data.local

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

class DatabaseTestRunner : AndroidJUnitRunner() {
  // Instrumentation must never start the production database initializer.
  override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
    super.newApplication(cl, Application::class.java.name, context)
}
