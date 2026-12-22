package com.example.data

import androidx.compose.ui.graphics.Color

enum class WardrobeSlot(val label: String) {
    OUTFIT("Outfit"),
    ACCESSORY("Accessory"),
    AURA("Aura")
}

data class WardrobeItem(
    val id: String,
    val name: String,
    val slot: WardrobeSlot,
    val primaryHex: String,
    val accentHex: String,
    val priceCoins: Int,
    val rarity: String = "Common"
)

data class StyleOption(
    val id: String,
    val label: String,
    val hex: String = "#22E4D6"
)

val DEFAULT_UNLOCKED_ITEMS = listOf(
    "outfit_hoodie_cyan",
    "outfit_tee_coral",
    "outfit_varsity",
    "acc_none",
    "acc_beanie",
    "aura_none",
    "aura_pulse"
)

object WardrobeCatalog {
    val skinTones = listOf(
        StyleOption("#F9DFC7", "Porcelain", "#F9DFC7"),
        StyleOption("#F1C27D", "Warm Sand", "#F1C27D"),
        StyleOption("#E0AC69", "Golden", "#E0AC69"),
        StyleOption("#C68642", "Caramel", "#C68642"),
        StyleOption("#9B643D", "Bronze", "#9B643D"),
        StyleOption("#6B4226", "Espresso", "#6B4226")
    )

    val hairStyles = listOf(
        StyleOption("waves", "Waves"),
        StyleOption("spiky", "Spiky"),
        StyleOption("bob", "Bob"),
        StyleOption("bun", "Top Bun"),
        StyleOption("fade", "Fade"),
        StyleOption("twintails", "Twins")
    )

    val hairColors = listOf(
        StyleOption("#1E1D2F", "Midnight", "#1E1D2F"),
        StyleOption("#5A3B2E", "Chestnut", "#5A3B2E"),
        StyleOption("#E6B85C", "Honey", "#E6B85C"),
        StyleOption("#22E4D6", "Cyber Cyan", "#22E4D6"),
        StyleOption("#FF5C8A", "Sakura Pink", "#FF5C8A"),
        StyleOption("#8B6BFF", "Violet", "#8B6BFF"),
        StyleOption("#ECEFF8", "Silver", "#ECEFF8")
    )

    val eyeColors = listOf(
        StyleOption("#1D2448", "Deep Navy", "#1D2448"),
        StyleOption("#4A3222", "Amber", "#4A3222"),
        StyleOption("#1D9B8D", "Jade", "#1D9B8D"),
        StyleOption("#5674D6", "Cobalt", "#5674D6"),
        StyleOption("#A44EE8", "Amethyst", "#A44EE8")
    )

    val outfits = listOf(
        WardrobeItem("outfit_hoodie_cyan", "Neon Hoodie", WardrobeSlot.OUTFIT, "#1A8C91", "#22E4D6", 0, "Starter"),
        WardrobeItem("outfit_tee_coral", "Sunset Tee", WardrobeSlot.OUTFIT, "#D94473", "#FFC857", 0, "Starter"),
        WardrobeItem("outfit_varsity", "Sky Varsity", WardrobeSlot.OUTFIT, "#2B3C7A", "#FFFFFF", 0, "Starter"),
        WardrobeItem("outfit_cyber_vest", "Cyber Vest", WardrobeSlot.OUTFIT, "#191E38", "#22E4D6", 120, "Rare"),
        WardrobeItem("outfit_sakura_coat", "Sakura Coat", WardrobeSlot.OUTFIT, "#FF7DA6", "#FFF0F5", 160, "Rare"),
        WardrobeItem("outfit_gold_blazer", "Luxe Blazer", WardrobeSlot.OUTFIT, "#29223B", "#FFC857", 240, "Epic")
    )

    val accessories = listOf(
        WardrobeItem("acc_none", "None", WardrobeSlot.ACCESSORY, "#343C66", "#7984AC", 0, "Starter"),
        WardrobeItem("acc_beanie", "Street Beanie", WardrobeSlot.ACCESSORY, "#FF5C8A", "#FFC857", 0, "Starter"),
        WardrobeItem("acc_shades", "Holo Shades", WardrobeSlot.ACCESSORY, "#12152A", "#22E4D6", 90, "Rare"),
        WardrobeItem("acc_headphones", "DJ Phones", WardrobeSlot.ACCESSORY, "#2A325C", "#FF5C8A", 110, "Rare"),
        WardrobeItem("acc_catears", "Neon Ears", WardrobeSlot.ACCESSORY, "#251E40", "#FF5C8A", 150, "Epic"),
        WardrobeItem("acc_crown", "Star Crown", WardrobeSlot.ACCESSORY, "#FFC857", "#FFF3C4", 280, "Epic")
    )

    val auras = listOf(
        WardrobeItem("aura_none", "Clear Floor", WardrobeSlot.AURA, "#343C66", "#7984AC", 0, "Starter"),
        WardrobeItem("aura_pulse", "Cyan Ring", WardrobeSlot.AURA, "#22E4D6", "#22E4D6", 0, "Starter"),
        WardrobeItem("aura_hearts", "Rose Halo", WardrobeSlot.AURA, "#FF5C8A", "#FF8FAB", 130, "Rare"),
        WardrobeItem("aura_stars", "Solar Orbit", WardrobeSlot.AURA, "#FFC857", "#22E4D6", 200, "Epic")
    )

    val allItems: List<WardrobeItem> = outfits + accessories + auras

    fun findItem(id: String): WardrobeItem? = allItems.firstOrNull { it.id == id }

    fun parseColor(hex: String, fallback: Color = Color(0xFF22E4D6)): Color = try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
