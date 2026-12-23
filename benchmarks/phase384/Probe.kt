package com.mymoney.app

import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job

/** Lab copy only. Never keep a strong reference to an Activity, job or ViewModel. */
internal object Probe {
  val queries = AtomicInteger()
  val compositions = AtomicInteger()
  val generations = mutableListOf<List<WeakReference<Any>>>()
  @Volatile var onQuery: ((String) -> Unit)? = null

  fun watch(activity: MainActivity, scope: CoroutineScope, vararg models: Any) {
    generations.add(listOf(activity, checkNotNull(scope.coroutineContext[Job]), *models).map { WeakReference(it) })
  }

  fun query(sql: String) {
    queries.incrementAndGet()
    onQuery?.invoke(sql)
  }
}
