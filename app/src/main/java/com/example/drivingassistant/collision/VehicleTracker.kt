package com.example.drivingassistant.collision

/**
 * Theo dõi đối tượng qua các khung hình liên tiếp bằng độ trùng IoU.
 *
 * - Mỗi khung hình: ghép tham lam các cặp (track, detection) cùng [VehicleClass.trackGroup]
 *   theo IoU giảm dần, chỉ nhận cặp có IoU >= [iouThreshold].
 * - Detection không ghép được tạo track mới với track ID tăng dần, không dùng lại ID.
 * - Track được xác nhận sau [confirmHits] lần thấy, để 1 khung hình nhận nhầm
 *   không thành 1 xe; lúc xác nhận là lúc đếm xe (mỗi ID đếm đúng 1 lần).
 * - Track không thấy quá [maxLostMs] (theo timestamp khung hình) thì bị xoá;
 *   xe xuất hiện lại sau đó nhận ID mới.
 * - Lớp của track là lớp có tổng confidence cao nhất qua các lần thấy, vì model
 *   có thể nhảy nhãn ô tô / xe tải giữa các khung hình.
 *
 * Không thread-safe: chỉ gọi trên luồng phân tích ảnh.
 */
class VehicleTracker(
    private val iouThreshold: Float = 0.25f,
    private val maxLostMs: Long = 1000L,
    private val confirmHits: Int = 3
) {

    class Track internal constructor(
        val id: Int,
        detection: VehicleDetection,
        timestampMs: Long
    ) {
        var box: NormBox = detection.box
            private set

        var confidence: Float = detection.confidence
            private set

        var hits: Int = 1
            private set

        var lastSeenMs: Long = timestampMs
            private set

        var confirmed: Boolean = false
            internal set

        // Chuỗi khoảng cách của track, cập nhật bởi CollisionPipeline
        val distanceHistory = DistanceHistory()

        // Chiều cao thật đo theo track, cập nhật bởi CollisionPipeline
        val heightEstimator = TrackHeightEstimator()

        // H đã dùng ở khung hình trước, để đổi tỉ lệ distanceHistory khi H đổi
        internal var heightMeters: Double? = null

        private val classScores = DoubleArray(VehicleClass.entries.size)

        init {
            classScores[detection.vehicleClass.ordinal] += detection.confidence.toDouble()
        }

        val vehicleClass: VehicleClass
            get() = VehicleClass.entries[classScores.indices.maxBy { classScores[it] }]

        internal fun update(detection: VehicleDetection, timestampMs: Long) {
            box = detection.box
            confidence = detection.confidence
            hits++
            lastSeenMs = timestampMs
            classScores[detection.vehicleClass.ordinal] += detection.confidence.toDouble()
        }
    }

    /**
     * visible: các track thấy ở khung hình này (cả chưa xác nhận).
     * newlyConfirmed: các track vừa được xác nhận ở khung hình này.
     */
    data class Result(
        val visible: List<Track>,
        val newlyConfirmed: List<Track>
    )

    private val tracks = mutableListOf<Track>()

    private var nextId = 1

    fun update(detections: List<VehicleDetection>, timestampMs: Long): Result {

        val pairs =
            buildList {
                tracks.forEachIndexed { trackIndex, track ->
                    detections.forEachIndexed { detIndex, det ->

                        if (track.vehicleClass.trackGroup != det.vehicleClass.trackGroup) {
                            return@forEachIndexed
                        }

                        val overlap = track.box.iou(det.box)

                        if (overlap >= iouThreshold) {
                            add(Triple(trackIndex, detIndex, overlap))
                        }
                    }
                }
            }.sortedByDescending { it.third }

        val matchedTracks = BooleanArray(tracks.size)
        val matchedDetections = BooleanArray(detections.size)

        val visible = mutableListOf<Track>()
        val newlyConfirmed = mutableListOf<Track>()

        pairs.forEach { (trackIndex, detIndex, _) ->

            if (matchedTracks[trackIndex] || matchedDetections[detIndex]) {
                return@forEach
            }

            matchedTracks[trackIndex] = true
            matchedDetections[detIndex] = true

            val track = tracks[trackIndex]
            track.update(detections[detIndex], timestampMs)
            visible += track
        }

        detections.forEachIndexed { detIndex, det ->
            if (!matchedDetections[detIndex]) {
                val track = Track(nextId++, det, timestampMs)
                tracks += track
                visible += track
            }
        }

        visible.forEach { track ->
            if (!track.confirmed && track.hits >= confirmHits) {
                track.confirmed = true
                newlyConfirmed += track
            }
        }

        tracks.removeAll { timestampMs - it.lastSeenMs > maxLostMs }

        return Result(visible, newlyConfirmed)
    }

    /** Số track đang giữ (cả track tạm mất dấu chưa quá [maxLostMs]). */
    val trackCount: Int get() = tracks.size
}
