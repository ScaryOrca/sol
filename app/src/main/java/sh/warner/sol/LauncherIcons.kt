package sh.warner.sol

enum class LauncherIconOption(
    val key: String,
    val iconRes: Int,
    val label: String,
) {
    MAIL("mail", R.drawable.ic_option_mail, "Mail"),
    MAIL_OUTLINE("mail_outline", R.drawable.ic_option_mail_outline, "Mail Outline"),
    MAIL_OPEN("mail_open", R.drawable.ic_option_mail_open, "Open Mail"),
    MAIL_INBOX("mail_inbox", R.drawable.ic_option_mail_inbox, "Inbox"),
    MAPS("maps", R.drawable.ic_option_maps, "Maps"),
    LOCATION_PIN("location_pin", R.drawable.ic_option_location_pin, "Location"),
    NAVIGATION("navigation", R.drawable.ic_option_navigation, "Navigation"),
    DIRECTIONS("directions", R.drawable.ic_option_directions, "Directions"),
    COMPASS("compass", R.drawable.ic_option_compass, "Compass"),
    ROBOT("robot", R.drawable.ic_option_robot, "Robot"),
    ROBOT_HEAD("robot_head", R.drawable.ic_option_robot_head, "Robot Head"),
    ROBOT_BOT("robot_bot", R.drawable.ic_option_robot_bot, "Bot"),
    BROWSER("browser", R.drawable.ic_option_browser, "Browser"),
    LOCALSEND("localsend", R.drawable.ic_option_localsend, "LocalSend"),
    DOWNLOAD("download", R.drawable.ic_option_download, "Download"),
    DIAMOND("diamond", R.drawable.ic_option_diamond, "Diamond"),
    TERMINAL("terminal", R.drawable.ic_option_terminal, "Terminal"),
    PHONE("phone", R.drawable.ic_option_phone, "Phone"),
    MESSAGES("messages", R.drawable.ic_option_messages, "Messages"),
    CHAT("chat", R.drawable.ic_option_chat, "Chat"),
    SMS("sms", R.drawable.ic_option_sms, "SMS"),
    FORUM("forum", R.drawable.ic_option_forum, "Forum"),
    CAMERA("camera", R.drawable.ic_option_camera, "Camera"),
    PHOTOS("photos", R.drawable.ic_option_photos, "Photos"),
    CALENDAR("calendar", R.drawable.ic_option_calendar, "Calendar"),
    CLOCK("clock", R.drawable.ic_option_clock, "Clock"),
    MUSIC("music", R.drawable.ic_option_music, "Music"),
    VIDEO("video", R.drawable.ic_option_video, "Video"),
    FILES("files", R.drawable.ic_option_files, "Files"),
    BOOK("book", R.drawable.ic_option_book, "Book"),
    CONTACTS("contacts", R.drawable.ic_option_contacts, "Contacts"),
    NOTES("notes", R.drawable.ic_option_notes, "Notes"),
    LOCK("lock", R.drawable.ic_option_lock, "Lock"),
    HEART("heart", R.drawable.ic_option_heart, "Heart"),
    MICROPHONE("microphone", R.drawable.ic_option_microphone, "Microphone"),
    CALCULATOR("calculator", R.drawable.ic_option_calculator, "Calculator"),
    SETTINGS("settings", R.drawable.ic_option_settings, "Settings"),
    WEATHER("weather", R.drawable.ic_option_weather, "Weather"),
    GAMES("games", R.drawable.ic_option_games, "Games"),
    SHOPPING("shopping", R.drawable.ic_option_shopping, "Shopping"),
    ;

    companion object {
        private val byKey = entries.associateBy { it.key }

        fun fromKey(key: String?): LauncherIconOption? = key?.let { byKey[it] }
    }
}
