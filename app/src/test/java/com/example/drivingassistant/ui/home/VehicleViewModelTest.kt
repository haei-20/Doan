package com.example.drivingassistant.ui.home

import androidx.lifecycle.viewModelScope
import com.example.drivingassistant.data.local.AppSettings
import com.example.drivingassistant.data.local.DistanceMethod
import com.example.drivingassistant.data.repository.SettingsRepository
import com.example.drivingassistant.data.repository.VehicleRepository
import com.example.drivingassistant.testing.MainDispatcherRule
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class VehicleViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    // Tạo khi test chạy (sau khi MainDispatcherRule đặt Dispatchers.Main), không tạo lúc khởi tạo lớp
    private val viewModel by lazy { VehicleViewModel(VehicleRepository(), SettingsRepository()) }

    private val state get() = viewModel.uiState.value

    // Dừng coroutine lắng nghe của ViewModel, không để rò sang test sau
    @After
    fun tearDown() {
        viewModel.viewModelScope.cancel()
    }

    /** Thêm xe qua hộp thoại; trả về câu báo lỗi, null khi đã lưu. */
    private fun add(name: String, bumper: String): String? {
        viewModel.openNewVehicle()
        viewModel.onNameChange(name)
        viewModel.onBumperTextChange(bumper)
        viewModel.save()

        return state.editor?.error
    }

    @Test
    fun openNewVehicle_startsWithDefaultBumper() {
        viewModel.openNewVehicle()

        val editor = state.editor!!
        assertNull(editor.vehicle)
        assertEquals("", editor.name)
        assertEquals("2", editor.bumperText)
        assertNull(editor.error)
    }

    @Test
    fun save_invalidInput_keepsDialogWithError() {
        assertEquals("Vui lòng nhập tên xe", add(" ", "2"))
        assertEquals("Camera → mũi xe từ 0 đến 5 m", add("Vios", "abc"))
        assertEquals("Camera → mũi xe từ 0 đến 5 m", add("Vios", "5,1"))

        assertTrue(state.vehicles.isEmpty())
        assertTrue(state.editor != null)
    }

    @Test
    fun inputChange_clearsError() {
        add(" ", "2")

        viewModel.onNameChange("Vios")
        assertNull(state.editor!!.error)

        viewModel.save()
        viewModel.openNewVehicle()
        viewModel.onBumperTextChange("abc")
        viewModel.save()
        viewModel.onBumperTextChange("1")
        assertNull(state.editor!!.error)
    }

    @Test
    fun add_selectsNewVehicleAndClosesDialog() {
        assertNull(add(" Vios ", "1,8"))
        assertNull(state.editor)

        assertNull(add("Xe tải", "0.9"))

        assertEquals(listOf("Vios", "Xe tải"), state.vehicles.map { it.name })
        assertEquals(1.8, state.vehicles[0].bumperOffsetMeters, 0.0)
        assertEquals(state.vehicles[1].id, state.activeVehicleId)
    }

    @Test
    fun edit_prefillsKeepsIdAndSelectsVehicle() {
        add("Vios", "1.85")
        add("Xe tải", "0.9")

        val id = state.vehicles[0].id

        viewModel.openEditVehicle(id)

        val editor = state.editor!!
        assertEquals(id, editor.vehicle?.id)
        assertEquals("Vios", editor.name)
        assertEquals("1,85", editor.bumperText)

        viewModel.onNameChange("Vios trắng")
        viewModel.onBumperTextChange("2")
        viewModel.save()

        assertNull(state.editor)
        assertEquals(listOf("Vios trắng", "Xe tải"), state.vehicles.map { it.name })
        assertEquals(2.0, state.vehicles[0].bumperOffsetMeters, 0.0)
        assertEquals(id, state.vehicles[0].id)
        assertEquals(id, state.activeVehicleId)
    }

    @Test
    fun closeEditor_discardsInput() {
        add("Vios", "1.8")

        viewModel.openEditVehicle(state.vehicles[0].id)
        viewModel.onNameChange("Khác")
        viewModel.closeEditor()

        assertNull(state.editor)
        assertEquals("Vios", state.vehicles[0].name)
    }

    @Test
    fun select_changesActiveVehicle() {
        add("Vios", "1.8")
        add("Xe tải", "0.9")

        val car = state.vehicles[0]

        viewModel.selectVehicle(car.id)

        assertEquals(car.id, state.activeVehicleId)
    }

    @Test
    fun delete_needsConfirmation() {
        add("Vios", "1.8")
        add("Xe tải", "0.9")

        val (car, truck) = state.vehicles

        viewModel.openEditVehicle(car.id)
        viewModel.requestDelete()
        assertTrue(state.editor!!.confirmDelete)

        viewModel.cancelDelete()
        assertFalse(state.editor!!.confirmDelete)
        assertEquals(2, state.vehicles.size)

        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertNull(state.editor)
        assertEquals(listOf(truck), state.vehicles)
        assertEquals(truck.id, state.activeVehicleId)
    }

    /** Hộp thoại thêm xe không có nút xoá. */
    @Test
    fun requestDelete_ignoredWhenAdding() {
        viewModel.openNewVehicle()
        viewModel.requestDelete()

        assertFalse(state.editor!!.confirmDelete)
    }

    /** Trạng thái hiệu chỉnh chỉ hiện với cách tính bằng đường chân trời. */
    @Test
    fun showCalibration_followsDistanceMethod() {
        assertFalse(state.showCalibration)

        AppSettings.updateDistanceMethod(DistanceMethod.HORIZON)
        assertTrue(state.showCalibration)

        AppSettings.updateDistanceMethod(DistanceMethod.CLASS_AVERAGE)
        assertFalse(state.showCalibration)
    }

    @Test
    fun metersText_trimsTrailingZeros() {
        assertEquals("2", metersText(2.0))
        assertEquals("1,85", metersText(1.85))
        assertEquals("0,5", metersText(0.5))
    }
}
