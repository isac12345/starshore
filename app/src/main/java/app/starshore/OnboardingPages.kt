package app.starshore

/** Isi tiga kartu perkenalan. Bahasa sederhana, tanpa istilah teknis. */
class OnboardingPage(val title: String, val body: String)

object OnboardingPages {
    const val PREF = "onboarded"

    val pages: List<OnboardingPage> = listOf(
        OnboardingPage(
            "Bersihkan",
            "Starshore mencari file yang aman dibuang: sampah sementara, installer lama, dan folder kosong."
        ),
        OnboardingPage(
            "Kompres",
            "Kecilkan video tanpa mengubah tampilannya. Coba Preview 5 detik dulu sebelum mulai."
        ),
        OnboardingPage(
            "Aman",
            "Yang kamu hapus disimpan 7 hari di Sampah. Salah hapus? Tinggal pulihkan."
        )
    )

    fun isLast(index: Int): Boolean = index >= pages.size - 1
}
