package com.example.cookbook

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import dagger.hilt.android.testing.HiltTestApplication

/** Runs instrumented tests on [HiltTestApplication] so `@HiltAndroidTest` classes can inject. */
class HiltTestRunner : AndroidJUnitRunner() {
  override fun newApplication(
    cl: ClassLoader?,
    className: String?,
    context: Context?,
  ): Application = super.newApplication(cl, HiltTestApplication::class.java.name, context)
}
