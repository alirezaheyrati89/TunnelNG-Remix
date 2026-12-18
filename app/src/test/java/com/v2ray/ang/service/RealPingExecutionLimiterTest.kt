package com.v2ray.ang.service

import com.v2ray.ang.enums.EConfigType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class RealPingExecutionLimiterTest {

    @Test
    fun customConfigMeasurementsRunConcurrently() {
        runBlocking {
            val entered = CountDownLatch(4)
            val release = CountDownLatch(1)

            val jobs = List(4) {
                async(Dispatchers.Default) {
                    RealPingExecutionLimiter.run(EConfigType.CUSTOM) {
                        entered.countDown()
                        release.await(5, TimeUnit.SECONDS)
                    }
                }
            }

            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
            } finally {
                release.countDown()
            }
            jobs.awaitAll()
        }
    }

    @Test
    fun generatedConfigMeasurementsRemainConcurrent() {
        runBlocking {
            val entered = CountDownLatch(2)
            val release = CountDownLatch(1)

            val jobs = List(2) {
                async(Dispatchers.Default) {
                    RealPingExecutionLimiter.run(EConfigType.VMESS) {
                        entered.countDown()
                        release.await(5, TimeUnit.SECONDS)
                    }
                }
            }

            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS))
            } finally {
                release.countDown()
            }
            jobs.awaitAll()
        }
    }
}
