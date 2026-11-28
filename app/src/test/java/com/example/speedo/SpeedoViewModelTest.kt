package com.example.speedo

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SpeedoViewModelTest {
    private fun newVm(): SpeedoViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("speedo", 0).edit().clear().commit()
        return SpeedoViewModel(app)
    }

    @Test
    fun defaultsAreKmhKeepOnAndOneSecond() {
        val vm = newVm()
        assertEquals(SpeedUnit.KMH, vm.unit.value)
        assertEquals(true, vm.keepOn.value)
        assertEquals(1000L, vm.intervalMs.value)
    }

    @Test
    fun unitChoicePersistsAcrossViewModels() {
        newVm().setUnit(SpeedUnit.KNOTS)
        val app = ApplicationProvider.getApplicationContext<Application>()
        assertEquals(SpeedUnit.KNOTS, SpeedoViewModel(app).unit.value)
    }

    @Test
    fun intervalIsClampedBeforeItIsStoredOrApplied() {
        val vm = newVm()
        vm.setIntervalMs(0L)
        assertEquals(SpeedTracker.MIN_INTERVAL_MS, vm.intervalMs.value)
        vm.setIntervalMs(999_999L)
        assertEquals(SpeedTracker.MAX_INTERVAL_MS, vm.intervalMs.value)
    }
}
