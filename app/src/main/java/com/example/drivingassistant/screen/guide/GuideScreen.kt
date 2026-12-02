package com.example.drivingassistant.screen.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.drivingassistant.ui.components.ScreenHeader
import com.example.drivingassistant.ui.components.SectionCard

private data class GuideSection(
    val title: String,
    val intro: String? = null,
    val points: List<String> = emptyList()
)

// Nội dung viết cho người dùng thông thường; số liệu khớp với ngưỡng trong code
// (CollisionRiskEvaluator, TrafficSceneTracker, VehicleProfile)
private val GuideSections = listOf(
    GuideSection(
        title = "Ứng dụng này làm gì?",
        intro = "Trợ lý lái xe dùng camera sau của điện thoại để quan sát đường phía trước " +
                "và nhắc bạn khi cần chú ý:",
        points = listOf(
            "Nhận diện biển báo giao thông Việt Nam và đèn tín hiệu, hiện lên màn hình và đọc " +
                    "tên biển bằng giọng nói.",
            "Nhận ra ô tô, xe máy, xe đạp, xe buýt, xe tải và người đi bộ phía trước, ước lượng " +
                    "khoảng cách và cảnh báo khi có nguy cơ va chạm.",
            "Nhắc giữ khoảng cách an toàn với xe phía trước.",
            "Ghi lại hành trình (quãng đường, thời gian, tốc độ, các cảnh báo) để xem lại trong " +
                    "Lịch sử, lọc được theo từng xe."
        )
    ),
    GuideSection(
        title = "Chuẩn bị lần đầu",
        points = listOf(
            "Đăng nhập tài khoản, cho phép ứng dụng dùng Camera và Vị trí (để nhận diện và đo " +
                    "tốc độ bằng GPS).",
            "Ở Trang chủ, thêm xe của bạn và nhập khoảng cách camera → mũi xe: đo ngang từ " +
                    "điện thoại tới mũi xe. Khoảng cách và cảnh báo được tính tới mũi xe của bạn.",
            "Nếu có nhiều xe, chọn đúng xe đang đi trước khi bắt đầu hành trình."
        )
    ),
    GuideSection(
        title = "Gắn điện thoại",
        points = listOf(
            "Dùng giá đỡ cố định, đặt điện thoại nằm ngang, camera sau nhìn thẳng ra phía trước.",
            "Không để cần gạt nước, nắp capô, đồ trên taplo hay miếng dán che camera.",
            "Giữ đúng một vị trí và góc gắn. Nếu dùng cách tính bằng đường chân trời mà đổi " +
                    "giá hoặc đổi góc, hãy hiệu chỉnh lại."
        )
    ),
    GuideSection(
        title = "Cách tính khoảng cách",
        intro = "Chọn trong Cài đặt → Cách tính khoảng cách. Cả hai cách đều tính khoảng cách " +
                "từ chiều cao khung xe trên ảnh; khác nhau ở chiều cao thật của xe phía trước.",
        points = listOf(
            "Chiều cao trung bình theo loại xe (mặc định): dùng ngay, không cần hiệu chỉnh. Có " +
                    "thể lệch với xe hoặc người cao, thấp khác mức trung bình.",
            "Đường chân trời: đo chiều cao riêng của từng xe phía trước nên chính xác hơn, nhưng " +
                    "cần hiệu chỉnh mỗi xe một lần. Xe chưa hiệu chỉnh thì ứng dụng tạm dùng " +
                    "chiều cao trung bình."
        )
    ),
    GuideSection(
        title = "Hiệu chỉnh camera (chỉ cho cách đường chân trời)",
        intro = "Hiệu chỉnh giúp ứng dụng biết camera đặt cao bao nhiêu và nhìn theo góc nào. " +
                "Thông số lưu riêng cho từng xe.",
        points = listOf(
            "Gắn điện thoại lên giá như khi lái, đỗ xe ở chỗ đường bằng phẳng.",
            "Có một ô tô khác đỗ phía trước, nằm trọn trong khung hình (không bị cắt ở mép trên " +
                    "hoặc dưới).",
            "Mở màn Hiệu chỉnh từ Cài đặt hoặc từ thẻ xe ở Trang chủ. Nhập chiều cao camera (từ " +
                    "mặt đường tới điện thoại) và chiều cao xe mẫu (để trống nếu không biết), chờ " +
                    "khung xe mẫu hiện rồi bấm Hiệu chỉnh.",
            "Tiêu cự camera được ứng dụng tự đọc từ điện thoại. Chỉ khi máy không cung cấp, màn " +
                    "hình mới hỏi thêm khoảng cách đã đo tới xe mẫu."
        )
    ),
    GuideSection(
        title = "Khi lái xe",
        points = listOf(
            "Bấm \"Bắt đầu hành trình\" ở Trang chủ. Chờ có tín hiệu GPS để đo tốc độ.",
            "Biển báo vừa nhận ra hiện ở góc trên bên phải màn hình và được đọc tên. Biển giới " +
                    "hạn tốc độ hiện thành biển tròn viền đỏ, các biển khác hiện thành thẻ có " +
                    "hình biển và tên. Thẻ tự ẩn sau vài giây khi không còn thấy biển.",
            "Khi thấy đèn tín hiệu hoặc đèn chuyển màu, ứng dụng đọc màu đèn (đỏ, vàng, xanh) và " +
                    "hiện ở góc trên bên phải màn hình.",
            "Khung quanh xe hoặc người phía trước ghi khoảng cách ước lượng và thời gian dự " +
                    "kiến tới va chạm (TTC) khi bạn đang tiến lại gần.",
            "Cảnh báo va chạm: \"Chú ý\" khi có thể chạm xe/người phía trước trong khoảng " +
                    "3 giây, \"Nguy hiểm\" khi dưới 2 giây. Khi có cảnh báo, cạnh dưới màn hình " +
                    "hiện dải vàng (chú ý) hoặc đỏ (nguy hiểm) ghi thời gian tới va chạm hoặc " +
                    "khoảng cách, cho tới khi hết nguy cơ.",
            "Nhắc giữ khoảng cách khi bạn chạy từ 10 km/h và bám xe trước gần hơn quãng đường " +
                    "đi được trong 2 giây.",
            "Xe đi ngược chiều không được tính vào cảnh báo.",
            "Có thể tắt màn hình hoặc mở ứng dụng khác: hành trình vẫn được ghi, thông báo " +
                    "\"Đang ghi hành trình\" hiện trên thanh thông báo, chạm vào để quay lại."
        )
    ),
    GuideSection(
        title = "Kết thúc và xem lại",
        points = listOf(
            "Bấm kết thúc để lưu hành trình, xem tóm tắt quãng đường, thời gian và tốc độ.",
            "Mở Lịch sử hành trình để xem lại các chuyến đi và các cảnh báo đã xảy ra."
        )
    ),
    GuideSection(
        title = "Lưu ý an toàn",
        points = listOf(
            "Ứng dụng chỉ hỗ trợ, không thay thế sự quan sát và phán đoán của bạn. Luôn tuân " +
                    "thủ biển báo, đèn tín hiệu và luật giao thông thực tế.",
            "Khoảng cách là ước lượng từ hình ảnh, có thể sai khi xe ở quá gần hoặc quá xa, " +
                    "trời tối, mưa, ngược sáng hoặc đường dốc.",
            "Ứng dụng có thể bỏ sót hoặc nhận nhầm biển báo, đèn, phương tiện.",
            "Không thao tác điện thoại khi đang lái. Thiết lập mọi thứ trước khi xuất phát."
        )
    ),
    GuideSection(
        title = "Gặp vấn đề?",
        points = listOf(
            "Khoảng cách lệch nhiều: kiểm tra khoảng cách camera → mũi xe, camera nhìn thẳng " +
                    "ra đường. Dùng cách đường chân trời thì kiểm tra chiều cao camera rồi hiệu " +
                    "chỉnh lại.",
            "\"Tín hiệu GPS yếu\": đi ra chỗ thoáng, bật Vị trí chính xác cho ứng dụng.",
            "Không nhận biển hay xe: lau camera, kiểm tra camera không bị che và nhìn thẳng " +
                    "ra đường.",
            "Không tải được lịch sử: kiểm tra kết nối mạng."
        )
    )
)

@Composable
fun GuideScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize()
    ) {

        ScreenHeader(
            title = "Hướng dẫn sử dụng",
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GuideSections.forEach { section ->
                    GuideCard(section)
                }
            }
        }
    }
}

@Composable
private fun GuideCard(section: GuideSection) {

    SectionCard(title = section.title) {

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            section.intro?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            section.points.forEach { point ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = point,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
