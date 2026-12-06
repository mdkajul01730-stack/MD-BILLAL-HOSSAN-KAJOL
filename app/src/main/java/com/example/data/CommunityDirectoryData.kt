package com.example.data

import com.example.model.CreatorSpotlight

object CommunityDirectoryData {

    private data class PoolSpec(
        val firstNames: List<String>,
        val lastNames: List<String>,
        val regions: List<String>,
        val languages: String,
        val coverKey: String
    )

    private val categories = listOf("Trending", "Music", "Chat", "Global", "Art")

    private val accentColors = listOf(
        0xFFFF4D6D,
        0xFF8B5CF6,
        0xFF2DD4BF,
        0xFFF59E0B,
        0xFFEC4899,
        0xFF10B981,
        0xFF6366F1,
        0xFFFB7185,
        0xFF38BDF8,
        0xFFA855F7,
        0xFFF43F5E,
        0xFF14B8A6
    )

    private val vibeEnTemplates = listOf(
        "Evening acoustic melodies & friendly live hangouts",
        "Cozy late-night talk, music & global friendship",
        "Live art vibes, travel stories & open video chats",
        "Chai & coffee hangout with fun Q&A",
        "Upbeat weekend music, dance & positive vibes",
        "Daily catch-up, cultural exchange & free chat"
    )

    private val vibeBnTemplates = listOf(
        "সন্ধ্যার গান ও সবার সাথে ফ্রি লাইভ আড্ডা",
        "রাতের গল্প, গান ও বিশ্বজুড়ে নতুন বন্ধু তৈরি",
        "লাইভ আর্ট সেশন, ভ্রমণের গল্প ও ফ্রি ভিডিও চ্যাট",
        "চায়ের আড্ডা, কবিতা ও মজার প্রশ্নোত্তর",
        "উইকেন্ডের মিউজিক ও প্রাণবন্ত লাইভ আড্ডা",
        "প্রতিদিনের হাসি-গল্প, সংস্কৃতি বিনিময় ও ফ্রি কল"
    )

    private val pools = listOf(
        // 7 * 5 = 35 South Asian female creators
        PoolSpec(
            firstNames = listOf("Ananya", "Nusrat", "Tasnim", "Fariha", "Sabina", "Mehjabin", "Priya"),
            lastNames = listOf("Rahman", "Jahan", "Ahmed", "Chowdhury", "Sultana"),
            regions = listOf("Dhaka • Bangladesh", "Chattogram • Bangladesh", "Sylhet • Bangladesh", "Rajshahi • Bangladesh", "Kolkata • India"),
            languages = "বাংলা • EN",
            coverKey = "south_asian"
        ),
        // 5 * 5 = 25 South Asian male creators
        PoolSpec(
            firstNames = listOf("Arif", "Tanvir", "Rafiq", "Farhan", "Nabil"),
            lastNames = listOf("Hasan", "Islam", "Karim", "Hossain", "Mahmud"),
            regions = listOf("Dhaka • Bangladesh", "Khulna • Bangladesh", "Sylhet • Bangladesh", "Chattogram • Bangladesh", "Kolkata • India"),
            languages = "বাংলা • EN",
            coverKey = "south_asian_male"
        ),
        // 7 * 5 = 35 East Asian creators
        PoolSpec(
            firstNames = listOf("Mei", "Hana", "Sora", "Yuna", "Aoi", "Linh", "Putri"),
            lastNames = listOf("Lin", "Sato", "Kim", "Chen", "Nguyen"),
            regions = listOf("Seoul • South Korea", "Tokyo • Japan", "Taipei • Taiwan", "Hanoi • Vietnam", "Singapore"),
            languages = "EN • ASIAN",
            coverKey = "east_asian"
        ),
        // 5 * 5 = 25 Latino male creators
        PoolSpec(
            firstNames = listOf("Mateo", "Lucas", "Diego", "Thiago", "Rafael"),
            lastNames = listOf("Silva", "Morales", "Gomez", "Castro", "Rojas"),
            regions = listOf("São Paulo • Brazil", "Madrid • Spain", "Buenos Aires • Argentina", "Mexico City • Mexico", "Bogotá • Colombia"),
            languages = "EN • ES/PT",
            coverKey = "latino_male"
        ),
        // 6 * 5 = 30 Afro-Latina creators
        PoolSpec(
            firstNames = listOf("Camila", "Sofía", "Valeria", "Lucía", "Isabella", "Mila"),
            lastNames = listOf("Santos", "Cruz", "Reyes", "Vega", "Mendoza"),
            regions = listOf("Rio • Brazil", "Havana • Cuba", "San Juan • PR", "Panama City • PA", "Lima • Peru"),
            languages = "EN • ES/PT",
            coverKey = "afro_latina"
        ),
        // 4 * 5 = 20 European artist creators
        PoolSpec(
            firstNames = listOf("Elena", "Clara", "Freya", "Astrid"),
            lastNames = listOf("Rossi", "Novak", "Lindqvist", "Laurent"),
            regions = listOf("Rome • Italy", "Prague • Czechia", "Paris • France", "Stockholm • Sweden", "Vienna • Austria"),
            languages = "EN • EU",
            coverKey = "european_artist"
        ),
        // 3 * 5 = 15 Arab/Turkish creators
        PoolSpec(
            firstNames = listOf("Zara", "Layla", "Yasmin"),
            lastNames = listOf("Al-Mansoor", "Hassan", "Nasser", "Demir", "Farah"),
            regions = listOf("Dubai • UAE", "Cairo • Egypt", "Amman • Jordan", "Doha • Qatar", "Istanbul • Turkey"),
            languages = "EN • AR/TR",
            coverKey = "arab_turkish"
        ),
        // 3 * 5 = 15 African female creators
        PoolSpec(
            firstNames = listOf("Amara", "Zuri", "Nia"),
            lastNames = listOf("Okafor", "Mensah", "Diallo", "Bello", "Kamau"),
            regions = listOf("Lagos • Nigeria", "Accra • Ghana", "Nairobi • Kenya", "Dakar • Senegal", "Cape Town • South Africa"),
            languages = "EN • AF",
            coverKey = "african_female"
        )
    )

    val creators: List<CreatorSpotlight> = buildList {
        var index = 1
        for (pool in pools) {
            for ((fIdx, first) in pool.firstNames.withIndex()) {
                for ((lIdx, last) in pool.lastNames.withIndex()) {
                    val region = pool.regions[(fIdx + lIdx) % pool.regions.size]
                    val category = categories[(index - 1) % categories.size]
                    val accent = accentColors[(index - 1) % accentColors.size]
                    val vibeIndex = (index - 1) % vibeEnTemplates.size
                    val count = 85 + ((index * 37) % 340)

                    add(
                        CreatorSpotlight(
                            id = "spot_%03d".format(index),
                            name = "$first $last",
                            region = region,
                            category = category,
                            languages = pool.languages,
                            vibeNoteEn = vibeEnTemplates[vibeIndex],
                            vibeNoteBn = vibeBnTemplates[vibeIndex],
                            coverKey = pool.coverKey,
                            accentHex = accent,
                            loungeCount = count
                        )
                    )
                    index++
                }
            }
        }
    }

    fun findCreator(idOrName: String): CreatorSpotlight? {
        val clean = idOrName.removePrefix("spot_host_").removePrefix("spot_user_").removePrefix("creator_live_")
        return creators.firstOrNull { it.id == clean || it.name.equals(clean, ignoreCase = true) }
    }
}
