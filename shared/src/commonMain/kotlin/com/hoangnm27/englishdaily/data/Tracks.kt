package com.hoangnm27.englishdaily.data

/** One field a learner uses English for. [id] is stored in content and settings and never changes. */
data class Track(val id: String, val labelVi: String, val icon: String, val en: String)

/**
 * Learning tracks (ADR 0009). Content items carry a list of track ids; an empty list means general
 * content (daily life, travel, small talk) that every learner sees. "work" marks content for any
 * workplace (meetings, email, presentations); it goes to every learner who picked at least one job.
 */
object Tracks {
    const val WORK = "work"

    /** Job tracks offered in onboarding and Settings, in display order. Icons are emoji code points. */
    val jobs = listOf(
        Track("it", "IT, phần mềm, QA", "1F4BB", "software and QA"),
        Track("office", "Văn phòng, hành chính", "1F5C2", "office administration"),
        Track("purchasing", "Mua hàng, nhà cung cấp", "1F4E6", "purchasing and supplier management in consumer electronics"),
        Track("sales", "Bán hàng", "1F91D", "sales"),
        Track("customer-service", "Chăm sóc khách hàng", "1F3A7", "customer service"),
        Track("marketing", "Marketing", "1F4E3", "marketing"),
        Track("hr", "Nhân sự", "1F465", "human resources"),
        Track("finance", "Tài chính, kế toán", "1F4CA", "finance and accounting"),
        Track("banking", "Ngân hàng", "1F3E6", "banking"),
        Track("logistics", "Logistics, xuất nhập khẩu", "1F69A", "logistics and import-export"),
        Track("real-estate", "Bất động sản", "1F3E0", "real estate"),
        Track("hospitality", "Nhà hàng, khách sạn", "1F37D", "restaurants and hotels"),
        Track("tourism", "Du lịch, lữ hành", "2708", "travel and tourism"),
        Track("healthcare", "Y tế, dược", "1FA7A", "healthcare and pharmacy"),
        Track("education", "Giáo dục", "1F393", "education"),
        Track("beauty-retail", "Làm đẹp, bán lẻ", "1F484", "beauty and retail"),
    )

    /** Every id a content item may carry. */
    val all: Set<String> = jobs.map { it.id }.toSet() + WORK

    /** The learner's jobs in English for the tutor prompt, such as "healthcare and pharmacy, sales"; null when none. */
    fun jobsEnglish(learnerTracks: Set<String>?): String? =
        jobs.filter { learnerTracks?.contains(it.id) == true }.map { it.en }.ifEmpty { null }?.joinToString(", ")

    fun label(id: String): String = jobs.firstOrNull { it.id == id }?.labelVi ?: if (id == WORK) "Công sở" else id

    /**
     * True when an item with [itemTracks] belongs in the course of a learner with [learnerTracks].
     * A null [learnerTracks] means the learner never chose (every profile made before 3.4.0): no
     * filter. An empty set means "daily life only".
     */
    fun eligible(itemTracks: List<String>, learnerTracks: Set<String>?): Boolean {
        if (learnerTracks == null || itemTracks.isEmpty()) return true
        if (itemTracks.any { it in learnerTracks }) return true
        return WORK in itemTracks && learnerTracks.any { it != WORK }
    }

    /** [items] eligible for the learner; the full list when none is (so a task is never empty). */
    fun <T> filter(items: List<T>, learnerTracks: Set<String>?, tracksOf: (T) -> List<String>): List<T> {
        if (learnerTracks == null) return items
        return items.filter { eligible(tracksOf(it), learnerTracks) }.ifEmpty { items }
    }

    /** Settings value -> set: null when the key was never written, empty for "daily life only". */
    fun parse(stored: String?): Set<String>? =
        stored?.split(',')?.map { it.trim() }?.filter { it in all }?.toSet()

    fun format(tracks: Set<String>): String = tracks.filter { it in all }.sorted().joinToString(",")
}
