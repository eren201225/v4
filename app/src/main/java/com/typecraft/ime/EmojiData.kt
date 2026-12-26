package com.typecraft.ime

import android.content.Context

data class EmojiCategory(val id: String, val icon: String, val label: String, val emojis: List<String>)
data class StickerItem(val id: String, val emoji: String, val title: String, val text: String, val bgHex: String, val bg2Hex: String)
data class GifReaction(
    val id: String,
    val emoji: String,
    val label: String,
    val payload: String,
    val bgHex: String,
    val bg2Hex: String,
    val anim: String,
    val category: String,
    val keywords: String
)

object EmojiData {
    private const val KEY_RECENTS = "recent_emojis"

    val CATEGORIES = listOf(
        EmojiCategory(
            "smileys", "😀", "Smileys",
            listOf(
                "😀","😃","😄","😁","😆","😅","🤣","😂","🙂","🙃","😉","😊","😇","🥰","😍","🤩",
                "😘","😗","😚","😋","😛","😜","🤪","😝","🤑","🤗","🤭","🤫","🤔","🤐","🤨","😐",
                "😑","😶","😏","😒","🙄","😬","😌","😔","😪","🤤","😴","😷","🤒","🤕","🤢","🤮",
                "🤧","🥵","🥶","🥴","😵","🤯","🤠","🥳","🥸","😎","🤓","🧐","😕","😟","🙁","😮",
                "😯","😲","😳","🥺","😦","😧","😨","😰","😥","😢","😭","😱","😖","😣","😞","😓",
                "😩","😫","🥱","😤","😡","😠","🤬","😈","👿","💀","☠️","💩","🤡","👻","👽","🤖",
                "❤️","🧡","💛","💚","💙","💜","🖤","🤍","🤎","💔","❣️","💕","💞","💓","💗","💖",
                "💘","💝","💟","🔥","✨","⭐","🌟","💫","💥","💯","💢","💦","💨","💤"
            )
        ),
        EmojiCategory(
            "people", "👍", "Gestures",
            listOf(
                "👋","🤚","🖐️","✋","🖖","👌","🤌","🤏","✌️","🤞","🤟","🤘","🤙","👈","👉","👆",
                "👇","☝️","👍","👎","✊","👊","🤛","🤜","👏","🙌","👐","🤲","🤝","🙏","✍️","💪",
                "🦾","🦵","🦶","👂","👃","🧠","👀","👁️","👅","👄","👶","👦","👧","👨","👩","🧑",
                "👴","👵","🙋","💁","🙅","🙆","🤦","🤷","🙇","💃","🕺","🏃","🚶","🧘"
            )
        ),
        EmojiCategory(
            "animals", "🐶", "Animals",
            listOf(
                "🐶","🐱","🐭","🐹","🐰","🦊","🐻","🐼","🐨","🐯","🦁","🐮","🐷","🐸","🐵","🙈",
                "🙉","🙊","🐔","🐧","🐦","🐤","🦆","🦅","🦉","🦇","🐺","🐗","🐴","🦄","🐝","🦋",
                "🐌","🐞","🐢","🐍","🦎","🦖","🦕","🐙","🦑","🦐","🦀","🐡","🐠","🐟","🐬","🐳",
                "🦈","🐊","🐘","🦒","🦓","🐎","🐕","🐈","🐓","🦚","🦜","🌸","🌺","🌻","🌹","🌷",
                "🌼","🌱","🌲","🌳","🌴","🌵","🍀","🍁","🍂","🍃","☀️","🌙","⭐","☁️","🌧️","⛈️","🌈"
            )
        ),
        EmojiCategory(
            "food", "🍕", "Food",
            listOf(
                "🍎","🍐","🍊","🍋","🍌","🍉","🍇","🍓","🫐","🍈","🍒","🍑","🥭","🍍","🥥","🥝",
                "🍅","🍆","🥑","🥦","🥬","🥒","🌶️","🌽","🥕","🧄","🧅","🥔","🥐","🍞","🥖","🧀",
                "🥚","🍳","🥞","🧇","🥓","🥩","🍗","🍖","🌭","🍔","🍟","🍕","🥪","🌮","🌯","🥗",
                "🍜","🍝","🍣","🍱","🍛","🍚","🍙","🥟","🍦","🍧","🍨","🍩","🍪","🎂","🍰","🧁",
                "🍫","🍬","🍭","☕","🍵","🧋","🥤","🧃","🍺","🍻","🥂","🍷","🍸","🍹"
            )
        ),
        EmojiCategory(
            "travel", "🚀", "Travel",
            listOf(
                "🚗","🚕","🚙","🚌","🚎","🏎️","🚓","🚑","🚒","🚐","🚚","🚜","🛵","🏍️","🚲","🛴",
                "🚂","🚆","🚇","✈️","🛫","🛬","🚀","🛸","🚁","⛵","🚢","⚓","⛽","🚦","🗺️","🧭",
                "🏔️","🌋","🏕️","🏖️","🏜️","🏝️","🏟️","🏛️","🏗️","🏠","🏡","🏢","🏥","🏦","🏨","🏫",
                "🕌","🛕","⛪","🌆","🌇","🌉","🌃","🌌","🎆","🎇","🗽","🗼","🏰"
            )
        ),
        EmojiCategory(
            "activities", "⚽", "Fun",
            listOf(
                "⚽","🏀","🏈","⚾","🥎","🎾","🏐","🏉","🥏","🎱","🏓","🏸","🏒","🏏","🎯","🎮",
                "🕹️","🎲","♟️","🧩","🎨","🎬","🎤","🎧","🎼","🎹","🥁","🎷","🎺","🎸","🎻","🎪",
                "🎭","🎟️","🎫","🏆","🥇","🥈","🥉","🏅","🎖️","🎉","🎊","🎈","🎁","🎀","🎂","🎄","🎆"
            )
        ),
        EmojiCategory(
            "objects", "💡", "Objects",
            listOf(
                "⌚","📱","📲","💻","⌨️","🖥️","🖨️","🖱️","📷","📹","🎥","📞","☎️","📺","📻","🎙️",
                "⏰","🔋","🔌","💡","🔦","🕯️","💸","💵","💳","💎","⚖️","🔧","🔨","⚙️","🔒","🔓",
                "🔑","🗝️","✂️","📌","📍","📎","📏","📐","📚","📖","📝","✏️","🖊️","📦","📫","💌","📅"
            )
        ),
        EmojiCategory(
            "symbols", "❤️", "Symbols",
            listOf(
                "✅","❌","⭕","❓","❗","⚠️","🚫","⛔","♻️","✳️","❇️","‼️","⁉️","💯","➕","➖","✖️","➗",
                "♾️","💲","🔔","🔕","🔊","🔇","🎵","🎶","💬","💭","🗨️","🗯️","💤","🔁","🔂","▶️","⏸️","⏹️",
                "⏺️","⬆️","⬇️","⬅️","➡️","↗️","↘️","↙️","↖️","↕️","↔️","🔄","🔙","🔚","🔛","🔜","🔝","🇮🇳","🇺🇸","🇬🇧"
            )
        )
    )

    private val searchKeywords = mapOf(
        "happy" to listOf("😀","😃","😄","😁","😊","🥰","😍","🤩","🥳"),
        "love" to listOf("❤️","😍","🥰","😘","💕","💖","💘","💝"),
        "laugh" to listOf("😂","🤣","😆","😅"),
        "sad" to listOf("😢","😭","😔","😞","🥺","💔"),
        "fire" to listOf("🔥","💯","✨","⚡","💥"),
        "ok" to listOf("👍","👌","✅","🤝","💯"),
        "hi" to listOf("👋","🙏","😊","🤗"),
        "india" to listOf("🇮🇳","🙏","🪔","🎉"),
        "party" to listOf("🥳","🎉","🎊","🎈","🎁","🍻"),
        "cool" to listOf("😎","🤩","🔥","💯","👌"),
        "food" to listOf("🍕","🍔","🍟","🌮","🍜","☕","🍰"),
        "music" to listOf("🎵","🎶","🎧","🎤","🎸")
    )

    val STICKERS = listOf(
        StickerItem("lit", "🔥", "LIT!", "🔥 LIT! 🔥", "#EA580C", "#DC2626"),
        StickerItem("rofl", "😂", "ROFL", "😂🤣 LOL!!", "#D97706", "#CA8A04"),
        StickerItem("loveu", "❤️", "LOVE U", "💖 Love you! 💖", "#E11D48", "#BE185D"),
        StickerItem("namaste", "🙏", "NAMASTE", "🙏 Namaste! ✨", "#7C3AED", "#4F46E5"),
        StickerItem("party", "🎉", "PARTY", "🎉 Let's celebrate! 🥳", "#2563EB", "#7C3AED"),
        StickerItem("nice", "👍", "NICE!", "👍 Awesome! ✅", "#16A34A", "#0D9488"),
        StickerItem("cool", "😎", "COOL", "😎 Smooth! ✨", "#0284C7", "#1D4ED8"),
        StickerItem("pls", "🥺", "PLS!", "🥺 Pretty please!", "#DB2777", "#9333EA"),
        StickerItem("facts", "💯", "100%", "💯 Facts only!", "#DC2626", "#991B1B"),
        StickerItem("boom", "🚀", "BOOM!", "🚀 To the moon! ✨", "#4F46E5", "#1E3A8A"),
        StickerItem("chai", "☕", "CHAI TIME", "☕ Chai time!", "#B45309", "#78350F"),
        StickerItem("night", "😴", "GOOD NIGHT", "😴 Good night 🌙", "#334155", "#0F172A")
    )

    val GIF_CATEGORIES = listOf("all" to "All", "hype" to "Hype", "laugh" to "Laugh", "love" to "Love", "react" to "React", "mood" to "Mood", "party" to "Party", "greet" to "Greet")

    val GIFS = listOf(
        // Hype (6)
        GifReaction("hype", "🔥", "HYPE!", "🔥🔥💯⚡", "#EA580C", "#DC2626", "shake", "hype", "fire lit mast op zabardast"),
        GifReaction("lit", "⚡", "LIT!", "⚡🔥💥", "#D97706", "#DC2626", "zoom", "hype", "energy electric power fire"),
        GifReaction("strong", "💪", "OP!", "💪🔥🏆", "#DC2626", "#B45309", "bounce", "hype", "strong gym boss power"),
        GifReaction("cool", "😎", "SWAG!", "😎🔥💯", "#0F172A", "#2563EB", "float", "hype", "swag cool attitude hero"),
        GifReaction("rocket", "🚀", "BOOM!", "🚀🔥✨", "#1D4ED8", "#7C3AED", "bounce", "hype", "rocket moon fast launch"),
        GifReaction("crown", "👑", "KING!", "👑🔥✨", "#B45309", "#F59E0B", "pulse", "hype", "king queen boss legend"),

        // Laugh (6)
        GifReaction("haha", "🤣", "HAHA!", "😂😂🤣🤣", "#D97706", "#EA580C", "shake", "laugh", "laugh funny hasna lol rofl"),
        GifReaction("lol", "😂", "LOL!", "😂😂💀", "#CA8A04", "#F59E0B", "bounce", "laugh", "laugh joke comedy funny"),
        GifReaction("rofl", "😹", "ROFL!", "😹🤣🔥", "#EA580C", "#F97316", "spin", "laugh", "cat laugh dead funny"),
        GifReaction("cringe", "😬", "OOPS!", "😬😅🙈", "#475569", "#64748B", "shake", "laugh", "awkward oops sorry galti"),
        GifReaction("wink", "😜", "CHEKY!", "😜😝✨", "#DB2777", "#F97316", "wave", "laugh", "wink tease masti funny"),
        GifReaction("skull", "💀", "DEAD!", "💀😭😭", "#1E293B", "#334155", "zoom", "laugh", "dead bruh funny shocked"),

        // Love (6)
        GifReaction("hearts", "❤️", "LOVE!", "❤️💕💖💗", "#E11D48", "#EC4899", "pulse", "love", "love pyar heart dil"),
        GifReaction("kiss", "😘", "KISS!", "😘💋💕", "#BE185D", "#EC4899", "zoom", "love", "kiss muah love pyar"),
        GifReaction("crush", "😍", "WOW U", "😍❤️✨", "#DB2777", "#EF4444", "pulse", "love", "crush cute pyaar pretty"),
        GifReaction("hug", "🤗", "HUG!", "🤗💛💕", "#EA580C", "#EC4899", "float", "love", "hug gale warm care love"),
        GifReaction("miss", "🥺", "MISS U", "🥺💔💕", "#7C3AED", "#DB2777", "float", "love", "miss yaad sad cute please"),
        GifReaction("couple", "💞", "MY ONE", "💞💖✨", "#9D174D", "#F43F5E", "spin", "love", "romance soul mate heart"),

        // React (6)
        GifReaction("clap", "👏", "CLAP!", "👏👏👏🎉", "#16A34A", "#0D9488", "pulse", "react", "clap bravo wah shabash"),
        GifReaction("whoa", "🤯", "WHOA!", "🤯💥✨", "#2563EB", "#7C3AED", "zoom", "react", "shock omg mind blown"),
        GifReaction("ok", "👌", "OKAY!", "👌✅😎", "#15803D", "#0284C7", "pulse", "react", "ok done theek hai nice"),
        GifReaction("yes", "👍", "YES!", "👍✅🔥", "#16A34A", "#22C55E", "bounce", "react", "yes haan agree confirm"),
        GifReaction("no", "🙅", "NOPE!", "🙅❌🚫", "#DC2626", "#991B1B", "shake", "react", "no nahi never stop"),
        GifReaction("eyes", "👀", "REALLY?", "👀🤔✨", "#334155", "#0284C7", "wave", "react", "sus look watch curious"),

        // Mood (6)
        GifReaction("cry", "😭", "OMG NO", "😭😭💔", "#475569", "#1E293B", "shake", "mood", "sad rona cry tears hurt"),
        GifReaction("angry", "😡", "ANGRY!", "😡💢🔥", "#991B1B", "#DC2626", "shake", "mood", "angry gussa mad rage"),
        GifReaction("sleepy", "😴", "SLEEPY", "😴💤🌙", "#1E3A8A", "#334155", "float", "mood", "sleep neend tired night"),
        GifReaction("chai", "☕", "CHAI!", "☕✨😋", "#78350F", "#B45309", "float", "mood", "chai tea coffee break"),
        GifReaction("hungry", "🍕", "HUNGRY", "🍕🍔🍟😋", "#B45309", "#D97706", "wave", "mood", "food bhook pizza khana"),
        GifReaction("chill", "😌", "CHILL", "😌🍃✨", "#0D9488", "#0284C7", "float", "mood", "relax peace calm vibe"),

        // Party (6)
        GifReaction("dance", "🕺", "DANCE", "🕺💃🎶✨", "#7C3AED", "#EC4899", "bounce", "party", "dance nach music vibe"),
        GifReaction("party", "🥳", "PARTY!", "🥳🎉🎊✨", "#6D28D9", "#2563EB", "bounce", "party", "party celebrate masti"),
        GifReaction("bday", "🎂", "HBD!", "🎂🎉🥳🎁", "#DB2777", "#7C3AED", "pulse", "party", "birthday hbd cake wish"),
        GifReaction("star", "🤩", "STAR!", "🤩🌟⭐✨", "#CA8A04", "#F59E0B", "spin", "party", "star super hit amazing"),
        GifReaction("win", "🏆", "WINNER", "🏆🎉🥇", "#B45309", "#CA8A04", "zoom", "party", "win trophy congrats jeet"),
        GifReaction("music", "🎧", "VIBE!", "🎧🎶🔥", "#0F172A", "#7C3AED", "pulse", "party", "music song gaana dj"),

        // Greet (6)
        GifReaction("hi", "👋", "HELLO!", "👋😊✨", "#0284C7", "#06B6D4", "wave", "greet", "hi hello hey namaste"),
        GifReaction("gm", "☀️", "GOOD AM", "☀️🌸✨", "#EA580C", "#F59E0B", "zoom", "greet", "good morning gm subah"),
        GifReaction("gn", "🌙", "GOOD PM", "🌙⭐💤", "#1E1B4B", "#4F46E5", "float", "greet", "good night gn raat bye"),
        GifReaction("thanks", "🙏", "THANKS", "🙏💛✨", "#0D9488", "#059669", "float", "greet", "thanks thank you shukriya"),
        GifReaction("namaste", "🪔", "NAMASTE", "🙏🪔✨", "#9333EA", "#EA580C", "pulse", "greet", "namaste pranam india"),
        GifReaction("bye", "🫡", "BYE!", "🫡👋✨", "#334155", "#0284C7", "wave", "greet", "bye tata see you later"),

        // Extra Viral (6)
        GifReaction("sorry", "🙇", "SORRY!", "🙇🙏💔", "#4F46E5", "#334155", "float", "mood", "sorry maaf apologize"),
        GifReaction("bruh", "😑", "BRUH!", "😑😒💀", "#334155", "#475569", "shake", "react", "bruh seriously boring"),
        GifReaction("money", "💸", "RICH!", "💸💰🤑", "#15803D", "#CA8A04", "bounce", "hype", "money paisa rich salary"),
        GifReaction("bhai", "🤝", "BHAI!", "🤝🔥💯", "#0369A1", "#16A34A", "pulse", "greet", "bhai bro dost friend"),
        GifReaction("congrats", "🎊", "CONGRATS", "🎊👏🎉✨", "#7C3AED", "#0D9488", "spin", "party", "congrats badhai success"),
        GifReaction("heart_fire", "❤️‍🔥", "ON FIRE", "❤️‍🔥🔥✨", "#DC2626", "#9D174D", "zoom", "love", "passion fire love crazy")
    )

    fun filterGifs(category: String, query: String): List<GifReaction> {
        val q = query.trim().lowercase()
        return GIFS.filter { g ->
            val catMatch = category == "all" || g.category == category
            val qMatch = q.isEmpty() || g.label.lowercase().contains(q) || g.keywords.contains(q) || g.category.contains(q)
            catMatch && qMatch
        }
    }

    val KITCHEN_BASES = listOf("😀","😂","😍","😎","🥺","😭","😡","🤯","🥳","👻","🤖","❤️","🔥","🐶","🐱")
    val KITCHEN_MIXERS = listOf("🔥","❤️","✨","💯","🎉","⚡","🌈","💎","👑","🌟","💥","🚀","🍕","☕","😎")

    fun combine(base: String, mixer: String): String = when {
        base == mixer -> "$base$base$base"
        mixer == "❤️" -> "$base💕$mixer"
        mixer == "🔥" -> "🔥$base🔥"
        mixer == "👑" -> "👑\n$base"
        else -> "$base + $mixer ✨"
    }

    fun search(query: String): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return CATEGORIES.first().emojis
        val hits = linkedSetOf<String>()
        searchKeywords.forEach { (k, list) ->
            if (k.contains(q) || q.contains(k)) hits.addAll(list)
        }
        if (hits.isEmpty()) {
            CATEGORIES.forEach { cat ->
                if (cat.label.lowercase().contains(q)) hits.addAll(cat.emojis)
            }
        }
        return if (hits.isEmpty()) CATEGORIES.first().emojis.take(24) else hits.toList()
    }

    fun getRecents(context: Context): List<String> {
        val raw = context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECENTS, "") ?: ""
        return if (raw.isBlank()) listOf("😀","😂","❤️","🔥","👍","🙏","🎉","😎")
        else raw.split("|").filter { it.isNotBlank() }
    }

    fun pushRecent(context: Context, emoji: String) {
        val list = getRecents(context).toMutableList()
        list.remove(emoji)
        list.add(0, emoji)
        context.getSharedPreferences(ThemeConfig.PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_RECENTS, list.take(18).joinToString("|")).apply()
    }
}
