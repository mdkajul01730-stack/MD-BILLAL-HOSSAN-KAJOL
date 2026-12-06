package com.example.model

enum class GiftCategory(val labelEn: String, val labelBn: String) {
    ALL("All", "সব"),
    POPULAR("Popular", "জনপ্রিয়"),
    LOVE("Love", "ভালোবাসা"),
    LUXURY("Luxury", "বিলাসবহুল"),
    VIP("VIP", "ভিআইপি")
}

data class GiftSticker(
    val id: String,
    val emoji: String,
    val nameEn: String,
    val nameBn: String,
    val category: GiftCategory,
    val accentHex: Long,
    val isGrandEffect: Boolean = false
)

object FreeGiftCatalog {
    val allGifts: List<GiftSticker> = listOf(
        // Popular
        GiftSticker("rose", "🌹", "Red Rose", "লাল গোলাপ", GiftCategory.POPULAR, 0xFFFF4D6D),
        GiftSticker("heart", "❤️", "Glowing Heart", "ভালোবাসা", GiftCategory.POPULAR, 0xFFF43F5E),
        GiftSticker("clap", "👏", "Applause", "হাততালি", GiftCategory.POPULAR, 0xFF2DD4BF),
        GiftSticker("fire", "🔥", "Fire Flame", "ফায়ার", GiftCategory.POPULAR, 0xFFF97316),
        GiftSticker("coffee", "☕", "Warm Coffee", "কফি কাপ", GiftCategory.POPULAR, 0xFFF59E0B),
        GiftSticker("balloon", "🎈", "Party Balloon", "বেলুন", GiftCategory.POPULAR, 0xFFEC4899),
        GiftSticker("cake", "🎂", "Party Cake", "বার্থডে কেক", GiftCategory.POPULAR, 0xFFA855F7),

        // Love
        GiftSticker("bouquet", "💐", "Flower Bouquet", "ফুলের তোড়া", GiftCategory.LOVE, 0xFFFB7185),
        GiftSticker("kiss", "💋", "Sweet Kiss", "মিষ্টি কিস", GiftCategory.LOVE, 0xFFE11D48),
        GiftSticker("teddy", "🧸", "Teddy Bear", "টেডি বিয়ার", GiftCategory.LOVE, 0xFFF59E0B),
        GiftSticker("ring", "💍", "Diamond Ring", "হীরার আংটি", GiftCategory.LOVE, 0xFF38BDF8, isGrandEffect = true),
        GiftSticker("letter", "💌", "Love Letter", "লাভ লেটার", GiftCategory.LOVE, 0xFFEC4899),
        GiftSticker("butterfly", "🦋", "Neon Butterfly", "প্রজাপতি", GiftCategory.LOVE, 0xFF8B5CF6),
        GiftSticker("chocolate", "🍫", "Gift Box", "চকলেট বক্স", GiftCategory.LOVE, 0xFFD97706),

        // Luxury
        GiftSticker("sportscar", "🏎️", "Sports Car", "স্পোর্টস কার", GiftCategory.LUXURY, 0xFFEF4444, isGrandEffect = true),
        GiftSticker("yacht", "🛥️", "Luxury Yacht", "বিলাসবহুল ইয়ট", GiftCategory.LUXURY, 0xFF06B6D4, isGrandEffect = true),
        GiftSticker("helicopter", "🚁", "Helicopter", "হেলিকপ্টার", GiftCategory.LUXURY, 0xFF6366F1, isGrandEffect = true),
        GiftSticker("castle", "🏰", "Royal Castle", "রাজপ্রাসাদ", GiftCategory.LUXURY, 0xFFA855F7, isGrandEffect = true),
        GiftSticker("diamond", "💎", "Blue Diamond", "নীল হীরা", GiftCategory.LUXURY, 0xFF38BDF8, isGrandEffect = true),
        GiftSticker("toast", "🥂", "Golden Toast", "গোল্ডেন টোস্ট", GiftCategory.LUXURY, 0xFFFBBF24),
        GiftSticker("watch", "⌚", "Luxury Watch", "লাক্সারি ঘড়ি", GiftCategory.LUXURY, 0xFF14B8A6),

        // VIP
        GiftSticker("crown", "👑", "Royal Crown", "রাজমুকুট", GiftCategory.VIP, 0xFFF59E0B, isGrandEffect = true),
        GiftSticker("lion", "🦁", "Golden Lion", "গোল্ডেন লায়ন", GiftCategory.VIP, 0xFFF97316, isGrandEffect = true),
        GiftSticker("dragon", "🐉", "Neon Dragon", "নিয়ন ড্রাগন", GiftCategory.VIP, 0xFF10B981, isGrandEffect = true),
        GiftSticker("rocket", "🚀", "Space Rocket", "রকেট লঞ্চ", GiftCategory.VIP, 0xFF6366F1, isGrandEffect = true),
        GiftSticker("fireworks", "🎆", "Fireworks", "আতশবাজি", GiftCategory.VIP, 0xFFEC4899, isGrandEffect = true),
        GiftSticker("trophy", "🏆", "Champion Cup", "চ্যাম্পিয়ন ট্রফি", GiftCategory.VIP, 0xFFEAB308, isGrandEffect = true),
        GiftSticker("mic", "🎤", "Golden Mic", "গোল্ডেন মাইক", GiftCategory.VIP, 0xFF8B5CF6)
    )
}
