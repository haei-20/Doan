package com.example.drivingassistant.testing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Cho viewModelScope chạy trên JVM: thay Dispatchers.Main bằng [dispatcher] (mặc định chạy
 * coroutine ngay, delay theo đồng hồ ảo của runTest) và xoá dữ liệu dùng chung (phiên đăng
 * nhập, cài đặt, xe, hành trình) trước và sau mỗi test.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
        resetSharedState()
    }

    override fun finished(description: Description) {
        // Xoá dữ liệu trước khi trả Main: coroutine của ViewModel còn lắng nghe StateFlow
        // sẽ được đánh thức và cần Main để chạy
        resetSharedState()
        Dispatchers.resetMain()
    }
}
