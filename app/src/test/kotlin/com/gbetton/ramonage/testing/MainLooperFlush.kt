package com.gbetton.ramonage.testing

import android.os.Looper
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.Shadows.shadowOf

/**
 * Runs what the main thread still has to run once a test and its compose rule are done, before Robolectric drops it.
 *
 * Compose's main dispatcher, shared by every test of the JVM, posts its work once and waits for it to run: when the
 * compose rule disposes of a screen that collects pages of Paging, the post is left on the main looper, which
 * Robolectric then empties, and the dispatcher never runs anything again in the next tests. Order this rule around the
 * compose rule: `@get:Rule(order = 0)`.
 */
class MainLooperFlush : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            try {
                base.evaluate()
            } finally {
                shadowOf(Looper.getMainLooper()).idle()
            }
        }
    }
}
