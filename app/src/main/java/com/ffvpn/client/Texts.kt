package com.ffvpn.client

import com.ffvpn.client.core.AppLanguage
import com.ffvpn.client.core.AppState
import com.ffvpn.client.core.Prefs

object Texts {
    private val language: AppLanguage get() = Prefs.language

    /**
     * The whole app in five languages: one line per string, English first.
     * Fixed lines take their Chinese wording from [zhText]; a line built from
     * values passes [zh] itself, because it cannot be looked up by its English.
     */
    private fun p(en: String, fa: String, ru: String, es: String, zh: String? = null): String =
        when (language) {
            // Persian is the only right-to-left language here, so it is where a
            // Latin word or a number has to be pinned in reading order.
            AppLanguage.FA -> Bidi.isolate(fa)
            AppLanguage.RU -> ru
            AppLanguage.ES -> es
            AppLanguage.EN -> en
            AppLanguage.ZH -> zh ?: zhText(en)
        }

    /** For a value that did not come from [p], such as an engine's own message. */
    fun ui(text: String): String =
        if (language == AppLanguage.FA) Bidi.isolate(text) else text

    /** Spanish is the only one of the four whose nouns agree with the number in front of them. */
    private fun es(count: Int, one: String, many: String): String =
        if (count == 1) one else many

    val appName: String
        get() = p("Niloofar VPN", "نیلوفر وی‌پی‌ان", "Niloofar VPN", "Niloofar VPN")

    val settings: String
        get() = p("Settings", "تنظیمات", "Настройки", "Ajustes")
    val back: String
        get() = p("Back", "بازگشت", "Назад", "Atrás")
    val auto: String
        get() = p("Auto", "خودکار", "Авто", "Auto")

    val languageLabel: String
        get() = p("Language", "زبان", "Язык", "Idioma")
    val languageHint: String
        get() = p(
            "Applies instantly across the app.",
            "فوراً در کل برنامه اعمال می‌شود.",
            "Мгновенно применяется во всём приложении.",
            "Se aplica al instante en toda la aplicación."
        )

    val connection: String
        get() = p("Connection", "اتصال", "Соединение", "Conexión")
    val mode: String
        get() = p("Mode", "حالت اتصال", "Режим", "Modo")

    fun modeLabel(mode: AppState.Mode): String = when (mode) {
        AppState.Mode.VPN -> p("VPN · device apps", "وی‌پی‌ان (برنامه‌های دستگاه)", "VPN · приложения устройства", "VPN · aplicaciones del dispositivo", "VPN · 设备应用")
        AppState.Mode.PROXY -> p("Proxy · SOCKS5 + HTTP", "پروکسی (ساکس و اچ‌تی‌تی‌پی)", "Прокси · SOCKS5 + HTTP", "Proxy · SOCKS5 + HTTP")
    }

    fun modeShort(mode: AppState.Mode): String = when (mode) {
        AppState.Mode.VPN -> p("VPN", "وی‌پی‌ان", "VPN", "VPN")
        AppState.Mode.PROXY -> p("Proxy", "پروکسی", "Прокси", "Proxy")
    }

    val modeHint: String
        get() = p(
            "In VPN mode apps use the tunnel except those excluded in split tunneling. In proxy mode only apps configured to use the local SOCKS5 proxy do.",
            "در حالت وی‌پی‌ان برنامه‌ها، به‌جز موارد مستثنی‌شده در تفکیک ترافیک، از تونل عبور می‌کنند. در حالت پروکسی فقط برنامه‌هایی که پروکسی SOCKS5 را تنظیم کرده‌اند.",
            "В режиме VPN приложения используют туннель, кроме исключённых в раздельном туннелировании. В режиме прокси — только приложения с настроенным локальным SOCKS5.",
            "En modo VPN las aplicaciones usan el túnel salvo las excluidas en el túnel dividido. En modo proxy solo lo hacen las aplicaciones configuradas para usar SOCKS5 local.",
            "VPN 模式下，除分流排除的应用外，其他应用使用隧道。代理模式下，只有配置了本地 SOCKS5 代理的应用使用代理。"
        )

    val splitTunnel: String
        get() = p("Split tunneling", "تفکیک ترافیک", "Раздельное туннелирование", "Túnel dividido", "应用分流")
    val splitTunnelHint: String
        get() = p(
            "Selected apps use the direct connection, outside the VPN. Applies to every core in VPN mode only.",
            "برنامه‌های انتخاب‌شده خارج از وی‌پی‌ان، از اتصال مستقیم استفاده می‌کنند. برای همهٔ هسته‌ها و فقط در حالت وی‌پی‌ان اعمال می‌شود.",
            "Выбранные приложения используют прямое подключение вне VPN. Применяется ко всем ядрам только в режиме VPN.",
            "Las aplicaciones seleccionadas usan la conexión directa, fuera de la VPN. Se aplica a todos los núcleos solo en modo VPN.",
            "选中的应用直接联网，不经过 VPN。适用于所有内核，仅在 VPN 模式下生效。"
        )
    val splitTunnelChoose: String
        get() = p("Choose excluded apps", "انتخاب برنامه‌های خارج از وی‌پی‌ان", "Выбрать исключённые приложения", "Elegir aplicaciones excluidas", "选择排除的应用")
    val splitTunnelSearch: String
        get() = p("Search name or package", "جست‌وجوی نام برنامه یا بسته", "Поиск по имени или пакету", "Buscar nombre o paquete", "搜索名称或包名")
    val splitTunnelEmpty: String
        get() = p("No matching apps", "برنامه‌ای یافت نشد", "Приложения не найдены", "No hay aplicaciones coincidentes", "没有匹配的应用")
    val splitTunnelClear: String
        get() = p("Clear selection", "پاک‌کردن انتخاب‌ها", "Сбросить выбор", "Borrar selección", "清除选择")
    val splitTunnelSave: String
        get() = p("Save", "ذخیره", "Сохранить", "Guardar", "保存")
    val splitTunnelUidHint: String
        get() = p(
            "Android also excludes apps that share a user ID with a selected app. With “Block connections without VPN” enabled, excluded apps may have no internet access.",
            "اندروید برنامه‌هایی با شناسهٔ کاربری مشترک با برنامهٔ انتخاب‌شده را نیز مستثنی می‌کند. اگر «مسدودکردن اتصال بدون وی‌پی‌ان» روشن باشد، برنامه‌های مستثنی‌شده ممکن است به اینترنت دسترسی نداشته باشند.",
            "Android также исключает приложения с общим UID. Если включена блокировка подключений без VPN, исключённые приложения могут остаться без интернета.",
            "Android también excluye aplicaciones que comparten un UID. Si se bloquean las conexiones sin VPN, las aplicaciones excluidas pueden quedarse sin internet.",
            "Android 也会排除与所选应用共用 UID 的应用。开启“阻止不使用 VPN 的连接”后，排除的应用可能无法联网。"
        )

    fun splitTunnelCount(count: Int): String = if (count == 0) {
        p("No apps excluded", "هیچ برنامه‌ای مستثنی نشده است", "Нет исключённых приложений", "Ninguna aplicación excluida", "没有排除的应用")
    } else {
        p(
            "$count app(s) excluded from VPN",
            "$count برنامه خارج از وی‌پی‌ان",
            "Приложений вне VPN: $count",
            "$count " + es(count, "aplicación excluida de la VPN", "aplicaciones excluidas de la VPN"),
            "$count 个应用不经过 VPN"
        )
    }

    val core: String
        get() = p("Core", "هسته", "Ядро", "Núcleo")

    val coreHint: String
        get() = p(
            "The engine that carries the tunnel. Firefox uses your account; the others need no sign-in.",
            "موتوری که تونل را حمل می‌کند. فایرفاکس با حساب شما کار می‌کند؛ بقیه ورود نمی‌خواهند.",
            "Движок, который держит туннель. Firefox работает через ваш аккаунт, остальным вход не нужен.",
            "El motor que lleva el túnel. Firefox usa tu cuenta; los demás no piden sesión."
        )

    /** The engine behind each core, shown plainly in the picker. */
    fun coreName(id: String): String = when (id) {
        "aether" -> p("Aether", "اتر", "Эфир", "Aether")
        "nulldpi" -> p("NullDPI", "NullDPI", "NullDPI", "NullDPI", "NullDPI")
        "psiphon" -> p("Psiphon", "سایفون", "Псифон", "Psiphon")
        "sunlion" -> p("Lion and Sun", "شیر و خورشید", "Лев и Солнце", "León y Sol")
        "sstp" -> p("SSTP", "اس‌اس‌تی‌پی", "SSTP", "SSTP")
        "lantern" -> p("Lantern", "لنترن", "Лантерн", "Lantern")
        "openrung" -> p("OpenRung", "اوپن‌رانگ", "OpenRung", "OpenRung", "OpenRung")
        "fluxcore" -> p("Fluxcore", "فلاکس‌کور", "Fluxcore", "Fluxcore", "Fluxcore")
        "veepn" -> p("VeePN", "وی‌پی‌ان", "VeePN", "VeePN", "VeePN")
        "geph" -> p("Geph", "گف", "Geph", "Geph", "Geph")
        "opera" -> p("Opera", "اپرا", "Opera", "Opera", "Opera")
        "firefox" -> p("Firefox", "فایرفاکس", "Файрфокс", "Firefox")
        "tor" -> p("Tor", "تور", "Тор", "Tor")
        else -> id
    }

    val serverLabel: String
        get() = p("Server", "سرور", "Сервер", "Servidor")

    fun serverTitle(core: String): String = p(
        "$core server",
        "سرور $core",
        "Сервер $core",
        "Servidor de $core",
        "$core 服务器"
    )

    val serverAuto: String
        get() = p(
            "Auto — fastest working server",
            "خودکار — سریع‌ترین سرور سالم",
            "Авто — самый быстрый рабочий сервер",
            "Auto: el servidor funcional más rápido"
        )

    val serverHint: String
        get() = p(
            "Auto checks the list and picks the fastest server that works. A chosen server is dialled on its own; if it fails, the connection fails instead of switching to another.",
            "حالت خودکار فهرست را بررسی می‌کند و سریع‌ترین سرور سالم را برمی‌گزیند. " +
                "سرور انتخاب‌شده به‌تنهایی شماره‌گیری می‌شود؛ اگر وصل نشود، اتصال شکست می‌خورد و سرور دیگری امتحان نمی‌شود.",
            "Авто проверяет список и выбирает самый быстрый рабочий сервер. Выбранный сервер используется один: если он не сработает, соединение завершится ошибкой, а не переключением на другой.",
            "Auto revisa la lista y elige el servidor funcional más rápido. El servidor elegido se marca por sí solo; si falla, la conexión falla en lugar de cambiar a otro."
        )

    val serverHintSstp: String
        get() = p(
            "The relay list comes from the built-in file or the VPN Gate card in Config tools.",
            "فهرست رله‌ها از فایل داخلی برنامه یا کارت «سرورهای sstp وی‌پی‌ان گیت» در ابزارهای تنظیمات می‌آید.",
            "Список релеев берётся из встроенного файла или карточки «SSTP-серверы VPN Gate» в инструментах настройки.",
            "La lista de relés viene del archivo integrado o de la tarjeta «Servidores VPN Gate SSTP» en las herramientas de configuración."
        )

    val serverRefresh: String
        get() = p("Refresh & test", "تازه‌سازی و تست", "Обновить и проверить", "Actualizar y probar")

    val serverRefreshing: String
        get() = p(
            "Testing servers…",
            "در حال بررسی سرورها…",
            "Проверяем серверы…",
            "Probando servidores…"
        )

    val serverEmpty: String
        get() = p(
            "No servers yet. Refresh the list.",
            "هنوز سروری نیست. فهرست را تازه کنید.",
            "Серверов пока нет. Обновите список.",
            "Aún no hay servidores. Actualiza la lista."
        )

    val serverNoneReachable: String
        get() = p(
            "No reachable servers right now.",
            "در حال حاضر سرور در دسترسی نیست.",
            "Сейчас нет доступных серверов.",
            "Ahora mismo no hay servidores accesibles."
        )

    fun serverTested(count: Int): String = p(
        "$count reachable servers, fastest first",
        "$count سرور در دسترس، سریع‌ترین اول",
        "Доступных серверов: $count, быстрые первыми",
        "$count ${es(count, "servidor accesible", "servidores accesibles")}, el más rápido primero",
        "$count 个可达服务器，按速度排序"
    )

    val serverTestedLoad: String
        get() = p(
            "gateways online, least loaded first",
            "گیت‌وی در دسترس، کم‌بارترین اول",
            "шлюзов в сети, наименее загруженные первыми",
            "puertas de enlace en línea, las menos cargadas primero"
        )

    val serverUnreachable: String
        get() = p("unreachable", "در دسترس نیست", "недоступен", "no disponible")

    val engineMissing: String
        get() = p(
            "This core is not available on this device.",
            "این هسته روی این دستگاه در دسترس نیست.",
            "Это ядро недоступно на данном устройстве.",
            "Este núcleo no está disponible en este dispositivo."
        )

    val endpointNotFound: String
        get() = p(
            "No working route was found. Check the network and try again.",
            "هیچ مسیر سالمی پیدا نشد. شبکه را بررسی کنید و دوباره تلاش کنید.",
            "Рабочий маршрут не найден. Проверьте сеть и попробуйте снова.",
            "No se encontró ninguna ruta funcional. Revisa la red e inténtalo de nuevo."
        )

    /**
     * Stage reported by the engines that keep their own server database: on the
     * first run they must fill it before any tunnel can be dialled.
     */
    const val STAGE_SERVER_DATABASE = "building server database"

    val serverDatabaseBootstrap: String
        get() = p(
            "The core is downloading server information. The first connection takes a while, please wait.",
            "هسته در حال دانلود اطلاعات سرورها است، اولین اتصال زمانبر هست، صبور باشید",
            "Ядро загружает сведения о серверах. Первое соединение занимает время, пожалуйста, подождите.",
            "El núcleo está descargando información de servidores. La primera conexión tarda un rato, espera."
        )

    /** Firefox has no anonymous free tier: it rides on the user's own account. */
    val firefoxSignInRequired: String
        get() = p(
            "Sign in to your Firefox Account in Settings first.",
            "اول از تنظیمات با حساب فایرفاکس خود وارد شوید.",
            "Сначала войдите в свой аккаунт Firefox в Настройках.",
            "Inicia primero tu sesión en la cuenta de Firefox dentro de Ajustes."
        )

    val firefoxAccount: String
        get() = p("Firefox Account", "حساب فایرفاکس", "Аккаунт Firefox", "Cuenta de Firefox")
    val firefoxAccountHint: String
        get() = p(
            "The Firefox core uses the free proxy that comes with any Firefox Account — no subscription. Only the sign-in token is kept, never the password.",
            "هستهٔ فایرفاکس از پروکسی رایگان که همراه هر حساب فایرفاکس است استفاده می‌کند — بدون اشتراک. " +
                "فقط توکن ورود نگه داشته می‌شود، هرگز رمز عبور.",
            "Ядро Firefox использует бесплатный прокси, который есть у любого аккаунта Firefox — без подписки. Сохраняется только токен входа, пароль — никогда.",
            "El núcleo de Firefox usa el proxy gratuito que incluye cualquier cuenta de Firefox, sin suscripción. Solo se guarda el token de sesión, nunca la contraseña."
        )
    val firefoxEmail: String
        get() = p("Email", "ایمیل", "Эл. почта", "Correo electrónico")
    val firefoxSignUp: String
        get() = p(
            "No Firefox Account yet? Sign up for free",
            "حساب فایرفاکس ندارید؟ رایگان ثبت‌نام کنید",
            "Нет аккаунта Firefox? Создайте его бесплатно",
            "¿Aún no tienes cuenta de Firefox? Regístrate gratis"
        )
    val noBrowser: String
        get() = p(
            "No browser is available to open the link.",
            "مرورگری برای باز کردن پیوند در دسترس نیست.",
            "Браузера, чтобы открыть ссылку, нет.",
            "No hay ningún navegador disponible para abrir el enlace."
        )
    val firefoxPassword: String
        get() = p("Password", "رمز عبور", "Пароль", "Contraseña")
    val signIn: String
        get() = p("Sign in", "ورود", "Войти", "Iniciar sesión")
    val signingIn: String
        get() = p("Signing in…", "در حال وارد شدن…", "Входим…", "Iniciando sesión…")
    val signOut: String
        get() = p("Sign out", "خروج", "Выйти", "Cerrar sesión")
    val firefoxNotSignedIn: String
        get() = p("Not signed in", "وارد نشده‌اید", "Вы не вошли", "Sin sesión iniciada")

    fun signedInAs(email: String): String =
        p("Signed in as $email", "وارد شده با $email", "Вы вошли как $email", "Sesión iniciada como $email", "已登录：$email")

    fun firefoxQuota(usage: String): String =
        p("Free bandwidth: $usage", "پهنای باند رایگان: $usage", "Бесплатный трафик: $usage", "Ancho de banda gratuito: $usage", "免费流量：$usage")

    val firefoxFieldsMissing: String
        get() = p(
            "Enter both the email and the password.",
            "هم ایمیل و هم رمز عبور را وارد کنید.",
            "Введите и почту, и пароль.",
            "Escribe el correo y la contraseña."
        )

    // ── Config tools: the card in Settings and the screen behind it ──

    val tools: String
        get() = p("Config tools", "ابزارهای تنظیمات", "Инструменты настройки", "Herramientas de configuración")
    val toolsBody: String
        get() = p(
            "Two tools collect the addresses the cores dial: an edge scanner for Lion and Sun, the VPN Gate list for SSTP. Both work from this device.",
            "دو ابزار آدرس‌های هسته‌ها را جمع می‌کنند: اسکنر لبهٔ سی‌دی‌ان برای شیر و خورشید، و فهرست وی‌پی‌ان گیت برای sstp. هر دو از همین دستگاه کار می‌کنند.",
            "Два инструмента собирают адреса для ядер: сканер CDN для Lion and Sun и список SSTP для VPN Gate. Оба работают с этого устройства.",
            "Dos herramientas recogen las direcciones que marcan los núcleos: un escáner de bordes para León y Sol, y la lista de VPN Gate para SSTP. Las dos funcionan desde este dispositivo."
        )
    val toolsHint: String
        get() = p(
            "Nothing is saved until you tap «Use these». With «Delete the old list» on, what the core used before is removed first; with it off, the new entries are added to it.",
            "تا «این‌ها را استفاده کن» را نزنید، چیزی نوشته نمی‌شود. با روشن بودن «فهرست قبلی حذف شود» اول لیست قبلی پاک می‌شود؛ با خاموش، جدیدها به آن اضافه می‌شوند.",
            "Ничего не сохранится, пока вы не нажмёте «Использовать это». Если «Удалить старый список» включён, старые адреса сначала удаляются; если выключен — новые добавляются к ним.",
            "Nada se guarda hasta que pulses «Usar estas». Si «Borrar la lista anterior» está activado, primero se elimina lo que usaba el núcleo; si está desactivado, las entradas nuevas se añaden a esa lista."
        )

    val replaceLists: String
        get() = p("Delete the old list", "فهرست قبلی حذف شود", "Удалить старый список", "Borrar la lista anterior")

    /** Said out loud when a second scan is tapped: the click landed, it is just too early. */
    val busyAlready: String
        get() = p(
            "One task is already running here. Wait for it or press stop.",
            "یک کار همین حالا در حال اجراست. صبر کنید یا دکمهٔ توقف را بزنید.",
            "Здесь уже выполняется задача. Подождите или нажмите «остановить».",
            "Ya hay una tarea en ejecución aquí. Espera a que termine o pulsa parar."
        )

    fun toolsInUse(ips: Int, snis: Int, hosts: Int, relays: Int): String =
        p(
            "Sun and Lion uses $ips IP(s) and $snis SNI value(s), $hosts host(s) · SSTP uses $relays relay(s)",
            "شیر و خورشید: $ips آی‌پی و $snis sni و $hosts هاست · sstp: $relays سرور",
            "Sun and Lion: $ips IP и $snis SNI, $hosts host · SSTP: $relays ретрансляторов",
            "Sol y León usa $ips IP y $snis ${es(snis, "valor", "valores")} SNI, $hosts host · SSTP usa $relays ${es(relays, "relé", "relés")}",
            "太阳与狮子使用 $ips 个 IP、$snis 个 SNI 值和 $hosts 个主机 · SSTP 使用 $relays 个中继"
        )

    val ipScanner: String
        get() = p("IP scanner", "آی‌پی اسکنر", "Сканер IP", "Escáner de IP")
    val vpngate: String
        get() = p("VPN Gate SSTP servers", "سرورهای sstp وی‌پی‌ان گیت", "SSTP-серверы VPN Gate", "Servidores VPN Gate SSTP")

    val preset: String
        get() = p("CDN group", "گروه سی‌دی‌ان", "Группа CDN", "Grupo CDN")
    val ipRanges: String
        get() = p("IP or CIDR list", "فهرست آی‌پی یا سی‌آی‌دی‌آر", "Список IP или CIDR", "Lista de IP o CIDR")
    val ipRangesHint: String
        get() = p(
            "One per line; 104.16.0.0/16 and 172.64.0.1-172.64.0.9 both work. Leave it empty to scan the group.",
            "هر خط یکی؛ 104.16.0.0/16 و 172.64.0.1-172.64.0.9 هر دو خوانده می‌شوند. خالی بگذارید تا خود گروه اسکن شود.",
            "По одному в строке; 104.16.0.0/16 и 172.64.0.1-172.64.0.9 тоже подходят. Оставьте пустым, чтобы сканировать группу.",
            "Uno por línea; 104.16.0.0/16 y 172.64.0.1-172.64.0.9 valen. Déjalo vacío para escanear el grupo."
        )
    val sniValues: String
        get() = p("SNI values", "مقادیر SNI", "Значения SNI", "Valores SNI")
    val sniValuesHint: String
        get() = p(
            "One per line. Empty means: try the group’s own list and keep whatever answers.",
            "هر خط یکی. خالی یعنی فهرست خود گروه امتحان شود و فقط جواب‌گیرها بمانند.",
            "По одному в строке. Пусто — проверить список самой группы и оставить те, что ответили.",
            "Uno por línea. Vacío significa: probar la lista propia del grupo y conservar lo que responda."
        )
    val httpHosts: String
        get() = p("HTTP Host values", "مقادیر HTTP Host", "Значения HTTP Host", "Valores Host de HTTP")
    val httpHostsHint: String
        get() = p(
            "One per line. The name the request asks for in its Host header; it has to differ from the SNI. Empty means the group’s own list.",
            "هر خط یکی. نامی که درخواست در سرِ Host می‌فرستد و باید با SNI فرق داشته باشد. خالی یعنی فهرست خود گروه.",
            "По одному в строке. Имя в заголовке Host; оно должно отличаться от SNI. Пусто — список самой группы.",
            "Uno por línea. Es el nombre que la petición escribe en su cabecera Host; tiene que ser distinto del SNI. Vacío significa la lista propia del grupo."
        )
    val concurrency: String
        get() = p("Parallel probes", "تست هم‌زمان", "Параллельные проверки", "Sondas en paralelo")
    val scanDepth: String
        get() = p("Scan depth", "عمق اسکن", "Глубина сканирования", "Profundidad del escaneo")
    val modeQuick: String
        get() = p("Quick", "سریع", "Быстрая", "Rápido")
    val modeBalanced: String
        get() = p("Balanced", "متوازن", "Сбалансированная", "Equilibrado")
    val modeDeep: String
        get() = p("Deep", "کامل", "Полная", "Profundo")

    fun modeDescription(samples: Int, cap: Int): String =
        p(
            if (samples == 0) "Every address in the list, up to $cap."
            else "$samples sample(s) per network, up to $cap addresses.",
            if (samples == 0) "همهٔ آدرس‌های فهرست، حداکثر $cap."
            else "هر شبکه $samples نمونه، حداکثر $cap آدرس.",
            if (samples == 0) "Все адреса списка, не больше $cap."
            else "По $samples образцу на сеть, не больше $cap адресов.",
            if (samples == 0) "Todas las direcciones de la lista, hasta $cap."
            else "$samples muestras por red, como máximo $cap direcciones.",
            if (samples == 0) "列表中的全部地址，最多 $cap 个。"
            else "每个网络 $samples 个样本，最多 $cap 个地址。"
        )

    val scoutSnis: String
        get() = p("Find working SNIs", "پیدا کردن sni سالم", "Найти рабочие SNI", "Buscar SNI que funcionen")
    val scoutingSnis: String
        get() = p("Probing SNIs…", "در حال تست sni…", "Проверяем SNI…", "Probando valores SNI…")

    fun scoutResult(snis: Int, hosts: Int): String =
        p(
            "$snis SNI value(s) and $hosts host(s) answered",
            "$snis sni و $hosts هاست پاسخ دادند",
            "Ответили SNI: $snis, хостов: $hosts",
            "$snis ${es(snis, "valor", "valores")} SNI y $hosts host respondieron",
            "$snis 个 SNI 值和 $hosts 个主机有响应"
        )

    val scoutNoSni: String
        get() = p(
            "No SNI answered from this network.",
            "هیچ sni از این شبکه پاسخ نداد.",
            "Из этой сети не ответил ни один SNI.",
            "Ningún SNI respondió desde esta red."
        )

    val startScan: String
        get() = p("Start scan", "شروع اسکن", "Начать сканирование", "Empezar el escaneo")
    val stopScan: String
        get() = p("Stop", "توقف", "Стоп", "Parar")
    val scanning: String
        get() = p("Scanning…", "در حال اسکن…", "Сканируем…", "Escaneando…")

    fun scanProgress(done: Int, total: Int, usable: Int): String =
        p(
            "Scanned $done/$total · $usable usable",
            "$done از $total اسکن شد · $usable قابل استفاده",
            "Просканировано $done/$total · доступно $usable",
            "Escaneadas $done/$total · $usable útiles",
            "已扫描 $done/$total · $usable 个可用"
        )

    val scanNoHits: String
        get() = p(
            "No address passed the test.",
            "هیچ آدرسی تست را رد نشد.",
            "Ни один адрес не прошёл проверку.",
            "Ninguna dirección superó la prueba."
        )

    fun scanFinished(usable: Int, total: Int): String =
        p("$usable usable out of $total", "$usable قابل استفاده از $total", "Доступно $usable из $total", "$usable útiles de $total", "$total 个中有 $usable 个可用")

    val copyAll: String
        get() = p("Copy all", "کپی همه", "Копировать всё", "Copiar todo")
    val copied: String
        get() = p("Copied", "کپی شد", "Скопировано", "Copiado")
    val useTop5: String
        get() = p("Use these 5", "این ۵ را استفاده کن", "Использовать эти 5", "Usar estas 5")
    val useTop20: String
        get() = p("Use these 20", "این ۲۰ را استفاده کن", "Использовать эти 20", "Usar estas 20")

    fun scannerKept(replaced: Boolean, ips: Int, snis: Int, hosts: Int): String =
        p(
            if (replaced) "Old list deleted · $ips IP(s), $snis SNI value(s), $hosts host(s)"
            else "Added to the old list · $ips IP(s), $snis SNI value(s), $hosts host(s)",
            if (replaced) "فهرست قبلی حذف شد · $ips آی‌پی، $snis sni و $hosts هاست"
            else "به فهرست قبلی اضافه شد · $ips آی‌پی، $snis sni و $hosts هاست",
            if (replaced) "Старый список удалён · $ips IP, $snis SNI, $hosts хостов"
            else "Добавлено к старому списку · $ips IP, $snis SNI, $hosts хостов",
            if (replaced) "Lista anterior borrada · $ips IP, $snis ${es(snis, "valor", "valores")} SNI, $hosts host"
            else "Añadido a la lista anterior · $ips IP, $snis ${es(snis, "valor", "valores")} SNI, $hosts host",
            if (replaced) "旧列表已删除 · $ips 个 IP、$snis 个 SNI 值、$hosts 个主机"
            else "已添加到旧列表 · $ips 个 IP、$snis 个 SNI 值、$hosts 个主机"
        )

    fun edgeRow(ip: String, sni: String, host: String, latencyMs: Int, ok: Int, tries: Int): String =
        p("$ip · $sni → $host · ${latencyMs}ms · $ok/$tries", "$ip · $sni · $host · ${latencyMs}ms · $ok/$tries",
            "$ip · $sni → $host · ${latencyMs}мс · $ok/$tries", "$ip · $sni → $host · ${latencyMs}ms · $ok/$tries",
            "$ip · $sni → $host · ${latencyMs}毫秒 · $ok/$tries")

    val fetchServers: String
        get() = p("Fetch the list", "گرفتن فهرست", "Загрузить список", "Obtener la lista")
    val fetchingServers: String
        get() = p("Reading vpngate.net…", "در حال خواندن vpngate.net…", "Читаем vpngate.net…", "Leyendo vpngate.net…")

    fun fetchedCount(count: Int): String =
        p(
            "$count SSTP server(s) on the page",
            "$count سرور sstp در صفحه پیدا شد",
            "На странице найдено SSTP-серверов: $count",
            "$count ${es(count, "servidor", "servidores")} SSTP en la página",
            "页面上有 $count 个 SSTP 服务器"
        )

    val fetchFailed: String
        get() = p(
            "vpngate.net could not be read. Use your VPN, and try again.",
            "vpngate.net خوانده نشد. با فیلترشکن امتحان کنید یا بعداً دوباره تلاش کنید.",
            "Не удалось прочитать vpngate.net. Попробуйте через VPN или позже.",
            "No se pudo leer vpngate.net. Usa tu VPN e inténtalo de nuevo."
        )
    val testHealth: String
        get() = p("Test which answer", "کدام‌ها جواب می‌دهند؟", "Какие отвечают?", "Probar cuáles responden")
    val testingHealth: String
        get() = p("Testing relays…", "در حال تست سرورها…", "Проверяем ретрансляторы…", "Probando relés…")

    fun healthResult(alive: Int, tcpOnly: Int, dead: Int): String =
        p(
            "$alive speak TLS, $tcpOnly TCP only, $dead silent",
            "$alive با tls، $tcpOnly فقط tcp، $dead بی‌صدا",
            "$alive работают по TLS, $tcpOnly — только TCP, $dead молчат",
            "$alive hablan TLS, $tcpOnly solo TCP, $dead silenciosos",
            "$alive 个支持 TLS，$tcpOnly 个仅 TCP，$dead 个无响应"
        )

    val restoreBuiltIn: String
        get() = p(
            "Delete the installed list (use the built-in one)",
            "حذف فهرست نصب‌شده (بازگشت به فهرست خود برنامه)",
            "Удалить установленный список (вернуть встроенный)",
            "Borrar la lista instalada (usar la incorporada)"
        )
    val vpngateFilter: String
        get() = p(
            "Skip Iran, Russia, China and North Korea",
            "سرورهای ایران، روسیه، چین و کره شمالی حذف شوند",
            "Пропустить Иран, Россию, Китай и КНДР",
            "Omitir Irán, Rusia, China y Corea del Norte"
        )

    fun filterResult(hidden: Int, shown: Int): String =
        p(
            "$hidden hidden by the country filter, $shown in the list",
            "$hidden با فیلتر کشوری حذف شد، $shown در فهرست است",
            "Фильтр по странам скрыл $hidden, в списке $shown",
            "$hidden ocultos por el filtro de países, $shown en la lista",
            "国家过滤已隐藏 $hidden 个，列表中有 $shown 个"
        )

    val vpngateHint: String
        get() = p(
            "VPN Gate publishes servers that change every day; a country flag with no relay behind it is normal. The list is fetched without a tunnel, so if the page does not load, open this screen while another core is connected.",
            "وی‌پی‌ان گیت سرورهایش را هر روز عوض می‌کند و پرچم کش بدون سرورِ زنده طبیعی است. این فهرست بدون تونل خوانده می‌شود؛ اگر صفحه باز نشد، همین صفحه را وقتی با هستهٔ دیگری وصل هستید باز کنید.",
            "VPN Gate меняет серверы каждый день; флаг страны без ретранслятора — это нормально. Список читается без туннеля, поэтому если страница не открылась, зайдите сюда, пока подключено другое ядро.",
            "VPN Gate publica servidores que cambian cada día; una bandera de país sin relé detrás es normal. La lista se descarga sin túnel, así que si la página no carga, abre esta pantalla con otro núcleo conectado."
        )

    fun relaysInstalled(count: Int): String =
        p(
            "$count relay(s) installed for SSTP",
            "$count سرور برای sstp نصب شد",
            "Для SSTP установлено ретрансляторов: $count",
            "$count ${es(count, "relé instalado", "relés instalados")} para SSTP",
            "已为 SSTP 安装 $count 个中继"
        )

    val builtInInUse: String
        get() = p(
            "The built-in list is in use",
            "فهرست خود برنامه در حال استفاده است",
            "Используется встроенный список",
            "Se está usando la lista incorporada"
        )

    val torBridges: String
        get() = p("Tor bridges", "بریج‌های تور", "Мосты Tor", "Puentes de Tor")
    val torBridgesSwitchHint: String
        get() = p(
            "Off: Tor dials a public relay. On: it goes through an obfs4 bridge.",
            "خاموش: تور به یک رله عمومی وصل می‌شود. روشن: از پل obfs4 عبور می‌کند.",
            "Выкл.: Tor подключается к публичному узлу. Вкл.: идёт через obfs4-мост.",
            "Apagado: Tor usa un nodo público. Encendido: pasa por un puente obfs4."
        )

    val torBridgesSwitch: String
        get() = p(
            "Connect through an obfs4 bridge",
            "اتصال از طریق بریج obfs4",
            "Подключаться через obfs4-мост",
            "Conectar a través de un puente obfs4"
        )
    val psiphonConduit: String
        get() = p(
            "Psiphon Conduit",
            "کاندوئیت سایفون",
            "Psiphon Conduit",
            "Psiphon Conduit",
            "Psiphon Conduit"
        )
    val psiphonConduitSwitchHint: String
        get() = p(
            "Off: straight to Psiphon's own servers. On: through volunteer WebRTC relays — slower, but it gets through where those servers are blocked.",
            "خاموش: مستقیم به سرورهای خود سایفون. روشن: از رله‌های داوطلبانهٔ WebRTC — کندتر، ولی جایی که آن سرورها بسته‌اند رد می‌شود.",
            "Выкл.: напрямую к серверам Psiphon. Вкл.: через добровольные WebRTC-узлы — медленнее, но проходит там, где серверы заблокированы.",
            "Apagado: directo a los servidores de Psiphon. Encendido: por nodos WebRTC voluntarios — más lento, pero pasa donde esos servidores están bloqueados.",
            "关闭：直连 Psiphon 服务器。开启：通过志愿者 WebRTC 中继——较慢，但在服务器被封时仍能连上。"
        )

    val psiphonConduitSwitch: String
        get() = p(
            "Connect through Conduit",
            "اتصال از طریق کاندوئیت",
            "Подключаться через Conduit",
            "Conectar a través de Conduit",
            "通过 Conduit 连接"
        )
    val psiphonConduitHint: String
        get() = p(
            "Only the Psiphon core reads this. Turning it on narrows the engine to its inproxy transports, so the tunnel is carried by Conduit relays instead of Psiphon's entry points.",
            "فقط هستهٔ سایفون این را می‌خواند. روشن‌کردنش موتور را به ترنسپورت‌های inproxy محدود می‌کند تا تونل به‌جای ورودی‌های سایفون از رله‌های کاندوئیت عبور کند.",
            "Это читает только ядро Psiphon. Включение сужает движок до транспортов inproxy, и туннель идёт через узлы Conduit, а не через входные точки Psiphon.",
            "Solo lo lee el núcleo de Psiphon. Al activarlo el motor se limita a sus transportes inproxy, así el túnel pasa por nodos Conduit en vez de las entradas de Psiphon.",
            "只有 Psiphon 内核会读取此项。开启后引擎只使用 inproxy 传输，隧道经由 Conduit 中继而非 Psiphon 入口。"
        )

    val dialerTitle: String
        get() = p(
            "Connection assistant",
            "دستیار اتصال",
            "Помощник соединения",
            "Asistente de conexión",
            "连接助手"
        )
    val dialerHint: String
        get() = p(
            "One path for every engine's own dials — pick one, not several.",
            "یک مسیر برای باز کردن‌های همهٔ موتورها — یکی را انتخاب کنید، نه چند تا.",
            "Один путь для соединений всех движков — выберите один, не несколько.",
            "Una sola ruta para las conexiones de todos los motores — elige una, no varias.",
            "为所有引擎的连接选择一条路径——只选一个，不要多个。"
        )
    val dialerOff: String
        get() = p(
            "Off",
            "خاموش",
            "Выкл.",
            "Apagado",
            "关闭"
        )
    val dialerOffDesc: String
        get() = p(
            "Engines dial their own servers as they are.",
            "هر موتور سرورهایش را به همان شکل عادی باز می‌کند.",
            "Движки набирают свои серверы как есть.",
            "Los motores marcan sus servidores tal cual.",
            "引擎按原样连接自己的服务器。"
        )
    val dialerNullDpi: String
        get() = p(
            "NullDPI",
            "NullDPI",
            "NullDPI",
            "NullDPI",
            "NullDPI"
        )
    val nullDpiSwitchHint: String
        get() = p(
            "Off: servers are dialed as they are. On: every server dial goes through the local NullDPI proxy, which desyncs the opening handshake so a filter cannot match the protocol it carries.",
            "خاموش: اتصال به سرورها به همان شکل عادی انجام می‌شود. روشن: هر اتصال به سرور از پروکسی محلی NullDPI می‌گذرد که دست‌دادن آغازین را ناهمگام می‌کند تا فیلتر نتواند پروتکل داخل آن را تشخیص دهد.",
            "Выкл.: соединения с серверами идут как есть. Вкл.: каждое соединение идёт через локальный прокси NullDPI, который рассогласовывает первое рукопожатие, и фильтр не может определить протокол внутри него.",
            "Apagado: las conexiones a los servidores van tal cual. Encendido: cada conexión pasa por el proxy local NullDPI, que desincroniza el handshake inicial para que el filtro no pueda reconocer el protocolo que lleva.",
            "关闭：与服务器照常连接。开启：每个连接都经由本地 NullDPI 代理，它会打散初始握手，使过滤器无法匹配其中的协议。"
        )


    /**
     * The line under the picker while NullDPI is itself the selected core: it is
     * the one core whose reach is limited by design, and a user who picks it has
     * to know what it cannot do before the sites that stay shut are blamed on it.
     */
    val nullDpiCoreNote: String
        get() = p(
            "Opens only sites whose address is not blocked: a filter that matches the domain name alone is bypassed, one that blocks the address itself is not.",
            "فقط سایت‌هایی را باز می‌کند که آی‌پی‌شان بلاک نشده باشد: فیلتری که فقط دامنه را می‌گیرد دور زده می‌شود، ولی فیلتری که خود آی‌پی را بلاک کرده باشد نه.",
            "Открывает только сайты, чей адрес не заблокирован: фильтр, который смотрит лишь на доменное имя, обходится, а блокировка по самому адресу — нет.",
            "Solo abre sitios cuya dirección no está bloqueada: se evita el filtro que mira únicamente el nombre del dominio, no el que bloquea la dirección.",
            "只能打开地址未被封锁的网站：只匹配域名的过滤会被绕过，封锁地址本身则不会。"
        )

    val nullDpiCoreFailed: String
        get() = p(
            "The NullDPI proxy did not start on this device.",
            "پروکسی NullDPI روی این دستگاه بالا نیامد.",
            "Прокси NullDPI не запустился на этом устройстве.",
            "El proxy NullDPI no arrancó en este dispositivo.",
            "NullDPI 代理未能在本设备上启动。"
        )

    val nullDpiStrategyTitle: String
        get() = p(
            "NullDPI strategy",
            "استراتژی NullDPI",
            "Стратегия NullDPI",
            "Estrategia de NullDPI",
            "NullDPI 策略"
        )
    val nullDpiStrategyHint: String
        get() = p(
            "How the core reshapes the opening handshake. The test tries each shape against sites this link filters by name and marks every one that gets through; you then pick one of the working shapes. Until then oob:+sni is used.",
            "نحوهٔ تغییر دست‌دادن آغازین توسط هسته. تست هر شکل را روی سایت‌هایی امتحان می‌کند که این لینک با نام فیلترشان می‌کند و هر شکلی که رد شود را سبز می‌کند؛ بعد خودتان یکی از شکل‌های کارآمد را انتخاب می‌کنید. تا آن موقع oob:+sni استفاده می‌شود.",
            "Как ядро изменяет первое рукопожатие. Тест пробует каждый вариант на сайтах, которые этот канал фильтрует по имени, и отмечает все прошедшие; затем вы выбираете один из рабочих вариантов. До этого используется oob:+sni.",
            "Cómo el núcleo reconfigura el handshake inicial. La prueba ensaya cada variante con sitios que este enlace filtra por nombre y marca todas las que pasan; luego eliges una de las que funcionan. Hasta entonces se usa oob:+sni.",
            "核心如何打散初始握手。测试会用每个策略访问此链路按名称过滤的网站，并标记所有能通过的策略；之后由你从可用的策略中选择一个。在此之前使用 oob:+sni。"
        )

    fun nullDpiStrategyDefault(label: String): String = p(
        "$label (default)",
        "$label (پیش‌فرض)",
        "$label (по умолчанию)",
        "$label (predeterminada)",
        "$label（默认）"
    )

    val nullDpiStrategyTest: String
        get() = p(
            "Test my network",
            "تست شبکهٔ من",
            "Проверить мою сеть",
            "Probar mi red",
            "测试我的网络"
        )

    val nullDpiStrategyTesting: String
        get() = p(
            "Testing every strategy…",
            "در حال تست همهٔ استراتژی‌ها…",
            "Проверяются все стратегии…",
            "Probando todas las variantes…",
            "正在测试所有策略…"
        )

    /** Shown after a test that found more than one working shape. */
    fun nullDpiStrategyGreen(labels: String): String = p(
        "These strategies work on this network: $labels. Pick one — the app remembers the one you pick.",
        "این استراتژی‌ها روی این شبکه کار می‌کنند: $labels. یکی را انتخاب کنید — برنامه همان را به خاطر می‌سپارد.",
        "В этой сети работают: $labels. Выберите одну — приложение запомнит выбранную.",
        "Funcionan en esta red: $labels. Elige una: la app recordará la que elijas.",
        "在此网络可用：$labels。请选择其中一项——应用会记住你的选择。"
    )

    fun nullDpiStrategyScore(label: String, reached: Int, total: Int): String = p(
        "$label — $reached/$total",
        "$label — $reached/$total",
        "$label — $reached/$total",
        "$label — $reached/$total",
        "$label — $reached/$total"
    )

    fun nullDpiStrategyNothing(label: String): String = p(
        "No strategy opened the test sites; kept $label. The control site did not open either, so the network itself is unreachable — check the connection before blaming the core.",
        "هیچ استراتژیی سایت‌های تست را باز نکرد؛ $label حفظ شد. سایت کنترل هم باز نشد، یعنی خود شبکه در دسترس نیست — پیش از متهم‌کردن هسته، اتصال اینترنت را بررسی کنید.",
        "Ни одна стратегия не открыла тестовые сайты; оставлена $label. Контрольный сайт тоже не открылся — сеть недоступна; проверьте подключение, прежде чем винить ядро.",
        "Ninguna variante abrió los sitios de prueba; se mantiene $label. El sitio de control tampoco abrió: la red no está disponible; revisa la conexión antes de culpar al núcleo.",
        "没有任何策略能打开测试网站；保留 $label。对照站点也打不开：网络本身不可达；请先检查连接，再怀疑核心。"
    )

    /**
     * The core works and the test sites do not: says plainly that the link
     * blocks their addresses, which is not something another handshake shape
     * can undo — otherwise the run reads as "every strategy failed".
     */
    fun nullDpiStrategyBlockedAddresses(label: String): String = p(
        "The core works — example.com opened — but none of the test sites did: this link blocks their addresses, which no handshake shape can change. Kept $label.",
        "هسته کار می‌کند — example.com باز شد — ولی هیچ‌کدام از سایت‌های تست باز نشد: این لینک آی‌پی‌شان را بلاک کرده و هیچ تغییری در دست‌دادن این را عوض نمی‌کند. $label حفظ شد.",
        "Ядро работает — example.com открылся — но ни один тестовый сайт нет: этот канал блокирует их адреса, и форма рукопожатия этого не изменит. Оставлена $label.",
        "El núcleo funciona —example.com abrió— pero ningún sitio de prueba: este enlace bloquea sus direcciones y ninguna variante del handshake lo cambia. Se mantiene $label.",
        "核心可用——example.com 已打开——但测试网站一个都没打开：此链路封锁了它们的地址，任何握手形式都改变不了。保留 $label。"
    )

    val killSwitch: String
        get() = p(
            "Kill switch",
            "کلید قطع اضطراری",
            "Kill switch",
            "Kill switch",
            "Kill switch"
        )
    val killSwitchHint: String
        get() = p(
            "If the tunnel drops, the VPN interface stays up and drops every packet instead of letting apps reach the network unprotected, until the tunnel is back or you stop the connection. It matters in VPN mode.",
            "اگر تونل بیفتد، رابط وی‌پی‌ان بالا می‌ماند و هر بسته را در همان‌جا دور می‌ریزد تا اپ‌ها بدون محافظت به شبکه نرسند — تا وقتی تونل برگردد یا خودتان اتصال را قطع کنید. در حالت VPN معنا دارد.",
            "Если туннель падает, VPN-интерфейс остаётся поднятым и отбрасывает каждый пакет, не давая приложениям выйти в сеть без защиты, — пока туннель не вернётся или вы не остановите соединение. Имеет значение в режиме VPN.",
            "Si el túnel se cae, la interfaz VPN sigue arriba y descarta cada paquete en lugar de dejar que las apps salgan a la red sin protección, hasta que el túnel vuelva o detengas la conexión. Importa en modo VPN.",
            "如果隧道断开，VPN 接口会保持开启并丢弃所有数据包，不让应用无保护地访问网络，直到隧道恢复或你手动断开。仅在 VPN 模式下有意义。"
        )
    val killSwitchSwitch: String
        get() = p(
            "Block traffic while the tunnel is down",
            "مسدودسازی ترافیک هنگام قطع تونل",
            "Блокировать трафик, пока туннель не работает",
            "Bloquear el tráfico mientras el túnel esté caído",
            "隧道断开时阻断流量"
        )
    val killSwitchSwitchHint: String
        get() = p(
            "Off: a dropped tunnel hands the device back to the bare network until it reconnects. On: nothing leaves the device unprotected in that window.",
            "خاموش: با افتادن تونل، دستگاه تا اتصال مجدد به شبکهٔ بی‌پوشش برمی‌گردد. روشن: در آن بازه هیچ چیزی بدون محافظت از دستگاه خارج نمی‌شود.",
            "Выкл.: при падении туннеля устройство возвращается в открытую сеть до переподключения. Вкл.: в этом окне ничего не покидает устройство без защиты.",
            "Apagado: si el túnel se cae, el dispositivo vuelve a la red abierta hasta reconectar. Encendido: en esa ventana nada sale del dispositivo sin protección.",
            "关闭：隧道断开后设备在重连前回到无保护网络。开启：该时段内任何内容都不会无保护地离开设备。"
        )
    val killSwitchBlocking: String
        get() = p(
            "Blocking — the tunnel is down, traffic is dropped until it is back",
            "در حال مسدودسازی — تونل قطع است و ترافیک تا بازگشتش دور ریخته می‌شود",
            "Блокировка — туннель не работает, трафик отбрасывается до его возврата",
            "Bloqueando — el túnel está caído, el tráfico se descarta hasta que vuelva",
            "阻断中——隧道已断开，流量将被丢弃直至恢复"
        )
    fun killSwitchBlockingDetail(detail: String): String =
        p(
            "Blocking — the tunnel is down, traffic is dropped until it is back",
            "در حال مسدودسازی — تونل قطع است و ترافیک تا بازگشتش دور ریخته می‌شود",
            "Блокировка — туннель не работает, трафик отбрасывается до его возврата",
            "Bloqueando — el túnel está caído, el tráfico se descarta hasta que vuelva",
            "阻断中——隧道已断开，流量将被丢弃直至恢复"
        ) + Bidi.isolate(
            p(
                " (last state: ",
                " (آخرین وضعیت: ",
                " (last state: ",
                " (último estado: ",
                "（最后状态："
            )
        ) + ui(detail) + Bidi.isolate(
            p(
                ")",
                ")",
                ")",
                ")",
                "）"
            )
        )

    val torBridgesHint: String
        get() = p(
            "Without a bridge, Tor first connects to a relay whose address is public, and a network that blocks Tor simply blocks those. A bridge looks like an ordinary TLS connection instead. Turning this on scans and tests bridges from this device.",
            "بدون بریج، تور اول به رله‌ای وصل می‌شود که آدرسش عمومی است و شبکه‌ای که تور را مسدود کرده، همان آدرس‌ها را می‌بندد. " +
                "بریج اما شبیه یک اتصال TLS معمولی به نظر می‌رسد. با روشن کردن این گزینه، بریج‌ها از روی همین دستگاه اسکن و تست می‌شوند.",
            "Без моста Tor сначала обращается к публичному реле, а сеть, блокирующая Tor, просто закрывает такие адреса. Мост же выглядит как обычное TLS-соединение. Если включить это, мосты будут найдены и проверены с этого устройства.",
            "Sin puente, Tor se conecta primero a un relé cuya dirección es pública, y una red que bloquea Tor simplemente bloquea esas direcciones. Un puente parece en cambio una conexión TLS normal. Al activarlo, la aplicación escanea y prueba puentes desde este dispositivo."
        )
    val scanBridges: String
        get() = p("Scan and test bridges", "اسکن و تست بریج‌ها", "Найти и проверить мосты", "Escanear y probar puentes")
    val scanningBridges: String
        get() = p("Scanning bridges…", "در حال اسکن بریج‌ها…", "Ищем мосты…", "Escaneando puentes…")
    val customBridges: String
        get() = p("Your own bridges", "بریج‌های خودتان", "Ваши мосты", "Tus propios puentes")
    val customBridgesHint: String
        get() = p(
            "One obfs4 line per row, exactly as you received it: obfs4 1.2.3.4:9001 FINGERPRINT cert=… iat-mode=0. A scan replaces the list it found itself but never these lines.",
            "هر بریج obfs4 در یک خط، دقیقاً همان‌طور که دریافت کرده‌اید: obfs4 1.2.3.4:9001 FINGERPRINT cert=… iat-mode=0. اسکن، فهرست خودش را عوض می‌کند نه این خط‌ها را.",
            "По одной строке obfs4 на строку, точно как вам её выдали: obfs4 1.2.3.4:9001 ОТПЕЧАТОК cert=… iat-mode=0. Сканирование заменяет найденный им список, но не эти строки.",
            "Una línea obfs4 por fila, exactamente como la recibiste: obfs4 1.2.3.4:9001 FINGERPRINT cert=… iat-mode=0. Un escaneo reemplaza la lista que encontró él mismo, pero nunca estas líneas."
        )
    val saveBridges: String
        get() = p("Save these bridges", "ذخیره این بریج‌ها", "Сохранить эти мосты", "Guardar estos puentes")

    val clearBridges: String
        get() = p(
            "Clear saved bridges",
            "پاک کردن بریج‌های تور",
            "Очистить сохранённые мосты",
            "Borrar los puentes guardados",
            "清除已保存的网桥"
        )

    val bridgesCleared: String
        get() = p(
            "All saved bridges were cleared.",
            "همهٔ بریج‌های ذخیره‌شده پاک شدند.",
            "Все сохранённые мосты удалены.",
            "Se borraron todos los puentes guardados.",
            "已清除所有已保存的网桥。"
        )

    fun bridgesSaved(accepted: Int, rejected: Int): String =
        p(
            if (rejected == 0) "$accepted bridge(s) saved"
            else "$accepted bridge(s) saved, $rejected not a valid obfs4 line",
            if (rejected == 0) "$accepted بریج ذخیره شد"
            else "$accepted بریج ذخیره شد، $rejected خط معتبر obfs4 نبود",
            if (rejected == 0) "Сохранено мостов: $accepted"
            else "Сохранено мостов: $accepted, ещё $rejected — не строка obfs4",
            if (rejected == 0) "Se ${es(accepted, "guardó", "guardaron")} $accepted ${es(accepted, "puente", "puentes")}"
            else "Se ${es(accepted, "guardó", "guardaron")} $accepted ${es(accepted, "puente", "puentes")}, $rejected ${es(rejected, "no es", "no son")} una línea obfs4 válida",
            if (rejected == 0) "$accepted 个网桥已保存"
            else "$accepted 个网桥已保存，$rejected 行不是有效的 obfs4"
        )

    val torNoBridges: String
        get() = p(
            "No bridge answered. Scan again, or connect without bridges.",
            "هیچ بریژی پاسخ نداد. دوباره اسکن کنید یا بدون بریج متصل شوید.",
            "Ни один мост не ответил. Ищите снова или подключитесь без мостов.",
            "Ningún puente respondió. Escanea otra vez, o conecta sin puentes."
        )
    val torEnableBridges: String
        get() = p(
            "Tor could not reach the network directly — enable «Connect through an obfs4 bridge» in Settings.",
            "تور نتوانست مستقیم به شبکه برسد — از تنظیمات «اتصال از طریق بریج obfs4» را فعال کنید.",
            "Tor не смог выйти в сеть напрямую — включите «Подключаться через obfs4-мост» в Настройках.",
            "Tor no pudo llegar a la red directamente: activa «Conectar a través de un puente obfs4» en Ajustes."
        )

    fun bridgeCount(total: Int, custom: Int): String = when {
        total == 0 -> p(
            "No bridge stored yet",
            "هنوز بریجی ذخیره نشده",
            "Мостов пока не сохранено",
            "Todavía no hay puentes guardados",
            "尚未保存任何网桥"
        )
        custom == 0 -> p(
            "$total reachable bridge(s) stored",
            "$total بریج قابل دسترس ذخیره شد",
            "Сохранено доступных мостов: $total",
            "$total ${es(total, "puente accesible guardado", "puentes accesibles guardados")}",
            "已保存 $total 个可达网桥"
        )
        else -> p(
            "$total bridge(s) ready · $custom entered by you",
            "$total بریج آماده · $custom از خودتان",
            "Готово мостов: $total · из них ваших: $custom",
            "$total ${es(total, "puente listo", "puentes listos")} · $custom ${es(custom, "escrito", "escritos")} por ti",
            "$total 个网桥就绪 · 其中 $custom 个由你输入"
        )
    }

    fun bridgeScanResult(reachable: Int, total: Int): String =
        p(
            "$reachable of $total bridges answered from this network",
            "$reachable بریج از $total بریج از این شبکه پاسخ داد",
            "Из $total мостов отвечали $reachable",
            "$reachable de $total puentes respondieron desde esta red",
            "$total 个网桥中有 $reachable 个从该网络响应"
        )

    /** Spells out that the scan itself keeps what it found, so no extra save is needed. */
    fun bridgeScanStored(result: String, stored: Int): String =
        p(
            "$result · $stored bridge(s) kept for Tor",
            "$result · $stored بریج برای تور نگه داشته شد",
            "$result · сохранено мостов: $stored",
            "$result · $stored ${es(stored, "puente guardado", "puentes guardados")} para Tor",
            "$result · 已保留 $stored 个网桥供 Tor 使用"
        )

    val share: String
        get() = p("Share on LAN", "اشتراک در شبکه محلی", "Раздать по локальной сети", "Compartir en LAN")
    val shareSwitch: String
        get() = p(
            "Share the proxy with devices on this network",
            "اشتراک پروکسی با دستگاه‌های شبکه",
            "Делиться прокси с устройствами этой сети",
            "Compartir el proxy con los dispositivos de esta red"
        )
    val shareHint: String
        get() = p(
            "Other devices on the same network can use these addresses, as a SOCKS5 proxy or as an HTTP proxy.",
            "دستگاه‌های دیگر همان شبکه می‌توانند از این آدرس‌ها به‌عنوان پروکسی SOCKS5 یا پروکسی HTTP استفاده کنند.",
            "Другие устройства этой сети могут использовать эти адреса как SOCKS5- или HTTP-прокси.",
            "Otros dispositivos de la misma red pueden usar estas direcciones como proxy SOCKS5 o HTTP.",
            "同一网络中的其他设备可以将这些地址用作 SOCKS5 代理或 HTTP 代理。"
        )
    val shareIdle: String
        get() = p(
            "Turns on automatically when connected.",
            "بعد از برقراری اتصال فعال می‌شود.",
            "Включается автоматически после подключения.",
            "Se activa solo al conectar."
        )
    val sharePreparing: String
        get() = p("Preparing the share…", "در حال آماده‌سازی اشتراک…", "Готовим раздачу…", "Preparando el compartido…")

    fun shareAddress(address: String): String =
        p(
            "LAN address: $address (SOCKS5)",
            "آدرس اشتراک: $address  (SOCKS5)",
            "Адрес раздачи: $address (SOCKS5)",
            "Dirección LAN: $address (SOCKS5)",
            "局域网地址：$address（SOCKS5）"
        )

    fun shareHttpAddress(address: String): String =
        p(
            "LAN address: $address (HTTP)",
            "آدرس اشتراک: $address  (HTTP)",
            "Адрес раздачи: $address (HTTP)",
            "Dirección LAN: $address (HTTP)",
            "局域网地址：$address（HTTP）"
        )

    // ── Support: the little gold coin on the home screen and the page behind it ──

    val donate: String
        get() = p(
            "Support the project",
            "حمایت از پروژه",
            "Поддержать проект",
            "Apoyar el proyecto",
            "支持项目"
        )

    val donateTitle: String
        get() = p(
            "Support Niloofar VPN",
            "حمایت از نیلوفر وی\u200cپی\u200cان",
            "Поддержать Niloofar VPN",
            "Apoya Niloofar VPN",
            "支持 Niloofar VPN"
        )

    val donateThanks: String
        get() = p(
            "Thank you for any financial support, even small amounts.",
            "برای هر مقدار حمایت مالی حتی مبالغ کم سپاسگذارم",
            "Спасибо за любую финансовую поддержку, даже за небольшие суммы.",
            "Gracias por cualquier apoyo financiero, incluso por cantidades pequeñas.",
            "感谢您的任何资金支持，即使金额很小。"
        )

    val donateQr: String
        get() = p(
            "QR code with the Monero address",
            "کد QR حاوی آدرس مونرو",
            "QR-код с адресом Monero",
            "Código QR con la dirección Monero",
            "包含门罗币地址的二维码"
        )

    val donateAddressLabel: String
        get() = p(
            "Monero address (XMR)",
            "آدرس مونرو (XMR)",
            "Адрес Monero (XMR)",
            "Dirección Monero (XMR)",
            "门罗币地址（XMR）"
        )

    val donateCopy: String
        get() = p("Copy address", "کپی آدرس", "Копировать адрес", "Copiar dirección", "复制地址")

    val donateCopied: String
        get() = p(
            "Address copied to clipboard",
            "آدرس کپی شد",
            "Адрес скопирован",
            "Dirección copiada",
            "地址已复制"
        )

    val donateHint: String
        get() = p(
            "Scan the code or copy the address to send XMR.",
            "کد را اسکن کنید یا آدرس را کپی کنید تا XMR بفرستید.",
            "Отсканируйте код или скопируйте адрес, чтобы отправить XMR.",
            "Escanea el código o copia la dirección para enviar XMR.",
            "扫描二维码或复制地址即可发送 XMR。"
        )

    val alerts: String
        get() = p("Alerts", "اعلان‌ها", "Уведомления", "Avisos")
    val soundSwitch: String
        get() = p("Sound when connected", "پخش صدا هنگام برقراری اتصال", "Звук при подключении", "Sonar al conectar")
    val soundHint: String
        get() = p(
            "A short chime plays the moment the tunnel comes up, even if the ringer is muted.",
            "همان لحظه‌ای که اتصال برقرار می‌شود یک صدای کوتاه پخش می‌شود؛ حتی اگر گوشی بی‌صدا باشد.",
            "Короткий сигнал звучит в момент подключения — даже если телефон без звука.",
            "Suena un tono corto en cuanto el túnel se levanta, aunque el teléfono esté en silencio."
        )

    val autoRetry: String
        get() = p("Retry automatically", "تلاش خودکار دوباره", "Повторять автоматически", "Reintentar automáticamente")
    val autoRetryHint: String
        get() = p(
            "Only a drop the user never asked for is retried: a stalled tunnel or a network change brings the app back with longer waits in between. Turning the connection off yourself, or cancelling, always stays final.",
            "فقط قطعی‌ای که خودتان نخواسته‌اید دوباره امتحان می‌شود: اگر تونل بی‌کار شود یا شبکه عوض شود، برنامه با فاصله‌های بیشتر اتصال را برمی‌گرداند. اما وقتی خودتان اتصال را قطع یا لغو می‌کنید، هیچ تلاش دوباره‌ای انجام نمی‌شود.",
            "Повторяется только обрыв, которого вы не хотели: зависший туннель или смена сети возвращают соединение с всё большими паузами. Если вы сами отключили или отменили — повтор не будет.",
            "Solo se reintenta una caída que el usuario no provocó: un túnel estancado o un cambio de red devuelven la aplicación, con esperas cada vez más largas. Apagar la conexión uno mismo, o cancelar, siempre queda definitivo."
        )

    val exiting: String
        get() = p(
            "Disconnecting and closing Niloofar VPN…",
            "در حال قطع اتصال و بستن نیلوفر وی‌پی‌ان…",
            "Отключаемся и закрываем Niloofar VPN…",
            "Desconectando y cerrando Niloofar VPN…"
        )

    fun retryIn(duration: String, attempt: Int): String =
        p(
            "Attempt $attempt failed · trying again in $duration",
            "تلاش $attempt بی‌نتیجه بود · تلاش دوباره تا $duration",
            "Попытка $attempt не удалась · следующая через $duration",
            "Intento $attempt fallido · nuevo intento en $duration",
            "第 $attempt 次尝试失败 · $duration 后重试"
        )

    /** One line naming the likely cause of a failed attempt, from the probes. */
    fun diagnosis(report: com.ffvpn.client.core.Diagnostics.Report): String = when {
        !report.dnsOk && !report.tcp443Ok && !report.tcp80Ok -> p(
            "Nothing leaves the network: not even an IP address answers. The connection itself is down.",
            "هیچ بسته‌ای از شبکه بیرون نمی‌رود؛ حتی یک آی‌پی هم پاسخ نمی‌دهد. خودِ اینترنت قطع است.",
            "Из сети не выходит ничего: не отвечает даже простой IP-адрес. Интернет не работает.",
            "Nada sale de la red: ni siquiera una dirección IP responde. La conexión está caída."
        )
        !report.dnsOk -> p(
            "IP addresses still answer but names do not resolve: this network's DNS is blocked.",
            "آی‌پی‌ها هنوز پاسخ می‌دهند اما نام‌ها تبدیل نمی‌شوند: DNS این شبکه بسته است.",
            "IP-адреса отвечают, но имена не разбираются: DNS этой сети заблокирован.",
            "Las direcciones IP siguen respondiendo pero los nombres no se resuelven: el DNS de esta red está bloqueado."
        )
        !report.tcp443Ok && report.tcp80Ok -> p(
            "Port 443 is closed while port 80 still answers: the cores that ride on TLS port 443 cannot work here.",
            "پورت ۴۴۳ بسته است در حالی که پورت ۸۰ پاسخ می‌دهد: هسته‌هایی که با TLS روی ۴۴۳ کار می‌کنند در این شبکه نمی‌توانند.",
            "Порт 443 закрыт, а 80 отвечает: ядра, работающие через TLS на 443, здесь бесполезны.",
            "El puerto 443 está cerrado mientras el 80 sí responde: los núcleos que viajan por TLS en el 443 no pueden funcionar aquí."
        )
        !report.tcp443Ok -> p(
            "Neither port 443 nor port 80 accepts a connection: the network only carries a little traffic.",
            "نه پورت ۴۴۳ باز می‌شود نه پورت ۸۰: این شبکه تقریباً چیزی رد و بدل نمی‌کند.",
            "Не открывается ни 443, ни 80: сеть едва что-то пропускает.",
            "Ni el puerto 443 ni el 80 aceptan una conexión: la red apenas transporta tráfico."
        )
        !report.tlsSniOk -> p(
            "TCP is open but the TLS handshake never completes: the network is killing TLS itself.",
            "مسیر TCP باز است اما دست‌دهی TLS کامل نمی‌شود: شبکه خودِ TLS را می‌کشد.",
            "TCP открывается, но TLS-рукопожатие не завершается: сеть убивает сам TLS.",
            "TCP está abierto pero el saludo TLS nunca termina: la red está matando el propio TLS."
        )
        !report.tlsPlainOk -> p(
            "TLS only works with a real SNI, so the cores that hide behind a fake address have the advantage here.",
            "TLS فقط با SNI واقعی کار می‌کند؛ اینجا هسته‌هایی که پشت یک نشانی جعلی پنهان می‌شوند شانس بیشتری دارند.",
            "TLS работает только с настоящим SNI — здесь выигрыш у ядер, прячущихся за подставным адресом.",
            "TLS solo funciona con un SNI real, así que aquí llevan ventaja los núcleos que se esconden detrás de una dirección falsa."
        )
        else -> p(
            "The network looks healthy: the servers of this core are the problem. Try another core.",
            "شبکه سالم به نظر می‌رسد؛ مشکل از سرورهای همین هسته است. یک هستهٔ دیگر را امتحان کنید.",
            "Сеть выглядит исправной: проблема в серверах этого ядра. Попробуйте другое ядро.",
            "La red parece sana: el problema son los servidores de este núcleo. Prueba con otro núcleo."
        )
    }

    val about: String
        get() = p("About", "درباره", "О приложении", "Acerca de")
    val aboutBody: String
        get() = p(
            "Niloofar VPN — a resilient tunnel for the open internet",
            "نیلوفر وی‌پی‌ان — تونل مقاوم برای اینترنت آزاد",
            "Niloofar VPN — устойчивый туннель в открытый интернет",
            "Niloofar VPN — un túnel resistente hacia el internet abierto"
        )

    fun version(name: String): String =
        p("Version $name", "نسخه $name", "Версия $name", "Versión $name", "版本 $name")

    val aboutHint: String
        get() = p(
            "If the connection stalls after switching networks, reconnect.",
            "اگر بعد از تغییر شبکه اتصال متوقف شد، دوباره وصل شوید.",
            "Если соединение зависло после смены сети — переподключитесь.",
            "Si la conexión se estanca al cambiar de red, vuelve a conectar."
        )

    val connect: String
        get() = p("Connect", "اتصال", "Подключиться", "Conectar")
    val cancel: String
        get() = p("Cancel", "لغو", "Отмена", "Cancelar")
    val disconnect: String
        get() = p("Disconnect", "قطع اتصال", "Отключиться", "Desconectar")

    val hintIdle: String
        get() = p("tap to start", "برای شروع", "нажмите, чтобы начать", "toca para empezar")
    val hintWaiting: String
        get() = p("please wait", "صبور باشید", "подождите", "espera un momento")
    val hintConnected: String
        get() = p("uptime", "مدت اتصال", "в сети", "tiempo conectado")
    val scale: String
        get() = p("/ 15:00", "از 15:00", "/ 15:00", "/ 15:00")

    val ready: String
        get() = p("Ready", "آماده", "Готово", "Listo")
    val connecting: String
        get() = p("Connecting…", "در حال اتصال…", "Подключение…", "Conectando…")

    /** Shown between the core's own "ready" and the app's "connected". */
    val verifyingTunnel: String
        get() = p(
            "Checking that YouTube and Facebook really open…",
            "در حال بررسی باز شدن یوتیوب و فیسبوک…",
            "Проверяем, открываются ли YouTube и Facebook…",
            "Comprobando que YouTube y Facebook abran de verdad…",
            "正在确认 YouTube 和 Facebook 是否真的可以打开…"
        )
    val disconnecting: String
        get() = p("Disconnecting…", "در حال قطع اتصال…", "Отключение…", "Desconectando…", "正在断开连接…")

    /** Shown while a new session waits for the previous engine to release the port. */
    val waitingForEngine: String
        get() = p(
            "Waiting for the previous core to close…",
            "در حال انتظار برای بسته شدن هسته قبلی…",
            "Ждём закрытия предыдущего ядра…",
            "Esperando a que se cierre el núcleo anterior…",
            "正在等待上一个核心关闭…"
        )
    val disconnectingHint: String
        get() = p(
            "Please wait until the core has completely stopped.",
            "لطفاً تا توقف کامل هسته صبر کنید.",
            "Пожалуйста, дождитесь полной остановки ядра.",
            "Espera hasta que el núcleo se haya detenido por completo.",
            "请等待内核完全停止。"
        )
    val connected: String
        get() = p("Connected", "متصل", "Подключено", "Conectado")
    val disconnected: String
        get() = p("Disconnected", "اتصال قطع شد", "Соединение разорвано", "Desconectado")
    val failed: String
        get() = p("Connection failed", "اتصال ناموفق", "Не удалось подключиться", "Conexión fallida")
    val stopped: String
        get() = p("Disconnected", "قطع شد", "Отключено", "Desconectado")
    val revoked: String
        get() = p("VPN permission revoked", "دسترسی وی‌پی‌ان لغو شد", "Доступ VPN отозван", "Permiso de VPN revocado")
    val denied: String
        get() = p("VPN permission was not granted", "دسترسی وی‌پی‌ان داده نشد", "Доступ VPN не выдан", "No se concedió el permiso de VPN")
    val timeout: String
        get() = p("Connection timed out", "زمان اتصال به پایان رسید", "Время подключения истекло", "La conexión expiró")
    val tunnelFailed: String
        get() = p(
            "Could not set up the network tunnel",
            "ساخت رابط شبکه ناموفق بود",
            "Не удалось создать сетевой туннель",
            "No se pudo crear el túnel de red"
        )

    fun status(code: Int): String = p("Status $code", "وضعیت $code", "Состояние $code", "Estado $code", "状态 $code")

    fun error(detail: String): String =
        if (detail.isBlank()) p("Error", "خطا", "Ошибка", "Error", "错误")
        else p("Error: $detail", "خطا: $detail", "Ошибка: $detail", "Error: $detail", "错误：$detail")

    fun startFailed(detail: String): String = p(
        "Could not start the tunnel: $detail",
        "راه‌اندازی تونل ناموفق بود: $detail",
        "Не удалось запустить туннель: $detail",
            "No se pudo iniciar el túnel: $detail",
        "无法启动隧道：$detail"
    )

    /** The same sentence, naming the sites that did not answer. */
    fun noTrafficDetail(detail: String): String =
        p(
            "The tunnel came up but nothing passed through it ($detail)",
            "تونل برقرار شد اما هیچ ترافیکی از آن رد نشد ($detail)",
            "Туннель поднялся, но через него ничего не прошло ($detail)",
            "El túnel se levantó pero nada pasó por él ($detail)",
            "隧道已建立，但没有任何流量通过（$detail）"
        )

    val noTraffic: String
        get() = p(
            "The tunnel came up but nothing passed through it",
            "تونل برقرار شد اما هیچ ترافیکی از آن رد نشد",
            "Туннель поднялся, но через него ничего не прошло",
            "El túnel se levantó pero nada pasó a través de él"
        )

    fun proxyDetail(socks: String, http: String): String =
        p(
            "SOCKS5 $socks · HTTP $http",
            "ساکس $socks · اچ‌تی‌تی‌پی $http",
            "SOCKS5 $socks · HTTP $http",
            "SOCKS5 $socks · HTTP $http",
            "SOCKS5 $socks · HTTP $http"
        )

    /** Line on the main screen naming the core that carries the traffic. */
    fun coreActiveDetail(name: String): String =
        p(
            "Connected with $name",
            "اتصال با $name برقرار است",
            "Подключено через $name",
            "Conectado con $name",
            "已通过 $name 连接"
        )

    /** The address the tunnel hands to the outside world, and where it lives. */
    val publicIp: String
        get() = p("Public IP", "آی‌پی عمومی", "Публичный IP", "IP pública", "公网 IP")
    val location: String
        get() = p("Location", "موقعیت مکانی", "Расположение", "Ubicación", "位置")
    val session: String
        get() = p("Session", "مدت اتصال", "Сеанс", "Sesión", "连接时长")

    /** Line on the main screen saying how long the successful attempt took. */
    fun connectTook(duration: String): String =
        p(
            "It took $duration to connect",
            "برقراری اتصال $duration طول کشید",
            "Подключение заняло $duration",
            "Conectar tardó $duration",
            "连接用时 $duration"
        )

    /** Line on the main screen saying how long the current session has been up. */
    fun sessionUptime(duration: String): String =
        p(
            "Session $duration",
            "مدت اتصال $duration",
            "Сеанс $duration",
            "Sesión $duration",
            "连接时长 $duration"
        )

    /** A span of time in words, e.g. `13s` / `13 ثانیه` / `13 с`. */
    fun duration(millis: Long): String {
        val total = (millis / 1000L).coerceAtLeast(0L)
        val hours = total / 3600L
        val minutes = (total % 3600L) / 60L
        val seconds = total % 60L
        val parts = buildList {
            if (hours > 0) add("$hours${p("h", " ساعت", " ч", " h")}")
            if (minutes > 0) add("$minutes${p("m", " دقیقه", " мин", " min")}")
            if (seconds > 0 && hours == 0L) add("$seconds${p("s", " ثانیه", " с", " s")}")
        }
        if (parts.isEmpty()) return p("under a second", "کمتر از یک ثانیه", "меньше секунды", "menos de un segundo", "不到一秒")
        return parts.joinToString(if (language == AppLanguage.FA) " و " else " ")
    }

    val patienceProgress: String
        get() = p(
            "Please wait, connecting can take up to 15 minutes",
            "شکیبا باشید، برقراری اتصال ممکن است تا ۱۵ دقیقه طول بکشد",
            "Подождите: подключение может занимать до 15 минут",
            "Espera, conectar puede tardar hasta 15 minutos"
        )

    /**
     * What the chosen core is doing right now, under the ring. [detail] is the
     * stage the engine reported; known stages get a fixed wording and anything
     * else is passed through as the engine wrote it.
     */
    fun progress(coreId: String, detail: String): String {
        val stage = detail.trim().lowercase()
        if (stage == STAGE_SERVER_DATABASE) return serverDatabaseBootstrap
        if (stage.startsWith("dialing ")) {
            val endpoint = detail.trim().substringAfter(' ')
            return p(
                "Dialing $endpoint",
                "در حال اتصال به $endpoint",
                "Соединение с $endpoint",
                "Marcando $endpoint",
                "正在连接 $endpoint"
            )
        }
        if (coreId == "tor" && stage.startsWith("bootstrapping")) {
            val percent = stage.substringAfter("bootstrapping").trim().toIntOrNull() ?: 0
            return p(
                "Building the Tor circuit… $percent%",
                "در حال ساختن مدار تور… ${percent}٪",
                "Строим цепочку Tor… $percent%",
            "Creando el circuito de Tor… $percent%",
                "正在构建 Tor 链路… $percent%"
            )
        }
        return when (coreId to stage) {
            "sunlion" to "connecting" ->
                p(
                    "Trying the current IPs and SNI values",
                    "در حال امتحان آی‌پی‌ها و sni های فعلی",
                    "Пробуем текущие IP и SNI",
            "Probando las IP y los valores SNI actuales"
                )
            "sunlion" to "scanning" ->
                p(
                    "Scanning for new IPs and SNI values",
                    "در حال اسکن برای به دست آوردن آی‌پی‌ها و sni های جدید",
                    "Ищем новые IP и SNI",
            "Buscando IP y valores SNI nuevos"
                )
            "aether" to "http2 scan" ->
                p(
                    "Scanning MASQUE and HTTP2 for an endpoint",
                    "در حال اسکن مسک و http2 برای پیدا کردن اندپوینت",
                    "Ищем точку доступа через MASQUE и HTTP2",
            "Buscando un extremo entre MASQUE y HTTP2"
                )
            "aether" to "automatic scan" ->
                p("Running the automatic scan…", "در حال اسکن اتوماتیک...", "Запускаем автоматический поиск…", "Ejecutando el escaneo automático…")
            "nulldpi" to "starting" ->
                p(
                    "Starting the local NullDPI proxy",
                    "در حال راه‌اندازی پروکسی محلی NullDPI",
                    "Запускаем локальный прокси NullDPI",
                    "Iniciando el proxy local NullDPI",
                    "正在启动本地 NullDPI 代理"
                )
            "sstp" to "connecting" ->
                p(
                    "Scanning and checking the available servers…",
                    "در حال اسکن و بررسی سرورهای موجود...",
                    "Проверяем доступные серверы…",
            "Escaneando y comprobando los servidores disponibles…"
                )
            "lantern" to "connecting" ->
                p(
                    "Finding servers we can connect to",
                    "در حال پیدا کردن سرورهای قابل اتصال",
                    "Ищем серверы, к которым можно подключиться",
            "Buscando servidores a los que se pueda conectar"
                )
            "openrung" to "connecting" ->
                p(
                    "Finding relays we can connect to",
                    "در حال پیدا کردن رله‌های قابل اتصال",
                    "Ищем релеи, к которым можно подключиться",
                    "Buscando relés a los que se pueda conectar",
                    "正在寻找可连接的中继"
                )
            "fluxcore" to "connecting" ->
                p(
                    "Finding gateways we can connect to",
                    "در حال پیدا کردن گیت‌وی‌های قابل اتصال",
                    "Ищем шлюзы, к которым можно подключиться",
                    "Buscando puertas de enlace a las que conectarse",
                    "正在寻找可连接的网关"
                )
            "veepn" to "connecting" ->
                p(
                    "Pinging VeePN servers and connecting",
                    "در حال پینگ سرورهای وی‌پی‌ان و اتصال",
                    "Пингуем серверы VeePN и подключаемся",
                    "Haciendo ping a los servidores de VeePN y conectando",
                    "正在 ping VeePN 服务器并连接"
                )
            "geph" to "connecting" ->
                p(
                    "Connecting to a Geph exit",
                    "در حال اتصال به یک خروجی گف",
                    "Подключаемся к выходу Geph",
                    "Conectando a una salida de Geph",
                    "正在连接 Geph 出口"
                )
            "geph" to "signing up" ->
                p(
                    "Registering a free Geph account",
                    "در حال ساختن حساب رایگان گف",
                    "Регистрируем бесплатный аккаунт Geph",
                    "Registrando una cuenta gratuita de Geph",
                    "正在注册免费的 Geph 账号"
                )
            "opera" to "connecting" ->
                p(
                    "Connecting to an Opera VPN region",
                    "در حال اتصال به یک منطقهٔ اپرا",
                    "Подключаемся к региону Opera",
                    "Conectando a una región de Opera",
                    "正在连接 Opera 区域"
                )
            "firefox" to "connecting" ->
                p("Refreshing the free server list", "در حال تازه کردن فهرست سرورهای رایگان", "Обновляем список бесплатных серверов", "Actualizando la lista de servidores gratuitos")
            "firefox" to "reading list" ->
                p("Reading the free server list", "در حال خواندن فهرست سرورهای رایگان", "Читаем список бесплатных серверов", "Leyendo la lista de servidores gratuitos")
            "firefox" to "opening tunnel" ->
                p(
                    "Opening the system tunnel",
                    "در حال باز کردن تونل سیستم",
                    "Открываем системный туннель",
                    "Abriendo el túnel del sistema"
                )
            "firefox" to "checking servers" ->
                p(
                    "Checking which servers answer",
                    "در حال بررسی اینکه کدام سرورها پاسخ می‌دهند",
                    "Проверяем, какие серверы отвечают",
            "Comprobando qué servidores responden"
                )
            "tor" to "connecting" ->
                p(
                    "Starting Tor and building a circuit",
                    "در حال راه‌اندازی تور و ساختن مدار",
                    "Запускаем Tor и строим цепочку",
            "Iniciando Tor y creando un circuito"
                )
            "tor" to "checking bridges" ->
                p(
                    "Scanning and testing obfs4 bridges",
                    "در حال اسکن و تست بریج‌های obfs4",
                    "Ищем и проверяем obfs4-мосты",
            "Escaneando y probando puentes obfs4"
                )
            else -> when {
                stage.isNotBlank() && stage != "connecting" && stage != "reconnecting" -> detail.trim()
                else -> connecting
            }
        }
    }

    val ports: String
        get() = p("Proxy ports", "پورت پروکسی‌ها", "Порты прокси", "Puertos del proxy")
    val socksPortLabel: String
        get() = p("SOCKS5 port", "پورت SOCKS5", "Порт SOCKS5", "Puerto SOCKS5")
    val httpPortLabel: String
        get() = p("HTTP port", "پورت HTTP", "Порт HTTP", "Puerto HTTP")
    val portsHint: String
        get() = p(
            "Every core listens on these ports. Changing them applies on the next connect.",
            "همهٔ هسته‌ها روی این پورت‌ها گوش می‌دهند. تغییر آن‌ها از اتصال بعدی اعمال می‌شود.",
            "Все ядра слушают эти порты. Изменения применятся при следующем подключении.",
            "Todos los núcleos escuchan en estos puertos. Los cambios se aplican en la conexión siguiente."
        )
    val portPrompt: String
        get() = p(
            "Port number (1024 – 65535)",
            "شمارهٔ پورت (۱۰۲۴ تا ۶۵۵۳۵)",
            "Номер порта (1024–65535)",
            "Número de puerto (1024 – 65535)"
        )
    val portInvalid: String
        get() = p(
            "Pick a free port between 1024 and 65535",
            "پورت آزاد بین ۱۰۲۴ تا ۶۵۵۳۵ را انتخاب کنید",
            "Выберите свободный порт от 1024 до 65535",
            "Elige un puerto libre entre 1024 y 65535"
        )

    fun lanDetail(socks: String, http: String): String {
        val both = listOf(socks, http).filter { it.isNotBlank() }.joinToString(" · ")
        return p(
            "LAN share · $both",
            "اشتراک در شبکه: $both",
            "Раздача по сети · $both",
            "Compartido en LAN · $both",
            "局域网共享 · $both"
        )
    }

    val detailIdle: String
        get() = p(
            "Tap the button to connect",
            "برای اتصال، دکمه بالا را لمس کنید",
            "Нажмите кнопку, чтобы подключиться",
            "Toca el botón para conectar"
        )

    val continueLabel: String
        get() = p("Continue", "ادامه", "Продолжить", "Continuar")

    val notificationConnecting: String
        get() = p("Connecting…", "در حال اتصال…", "Подключение…", "Conectando…")
    val notificationProxy: String
        get() = p("Proxy is active", "پروکسی فعال است", "Прокси работает", "El proxy está activo")
    val notificationVpn: String
        get() = p("VPN is active", "وی‌پی‌ان فعال است", "VPN работает", "La VPN está activa")

    val aetherUpstreamSwitch: String
        get() = p(
            "Route every engine through Aether",
            "عبور همهٔ موتورها از اتر",
            "Пускать все движки через Aether",
            "Enrutar todos los motores a través de Aether",
            "让所有引擎经由 Aether"
        )
    val aetherUpstreamSwitchHint: String
        get() = p(
            "Off: engines dial their own servers. On: their dials ride the Aether engine's local proxy — a path that looks like ordinary CDN traffic. Aether disappears from the engine list while this is on.",
            "خاموش: هر موتور سرورهای خودش را باز می‌کند. روشن: باز کردن‌ها از پروکسی محلی موتور اتر می‌گذرد — مسیری که شبیه ترافیک عادی CDN است. تا وقتی این روشن است، اتر از فهرست موتورها حذف می‌شود.",
            "Выкл.: движки сами набирают свои серверы. Вкл.: их соединения идут через локальный прокси движка Aether — путь, похожий на обычный CDN-трафик. Пока включено, Aether скрыт из списка движков.",
            "Apagado: los motores marcan sus propios servidores. Encendido: sus conexiones pasan por el proxy local del motor Aether — una ruta que parece tráfico normal de CDN. Aether desaparece de la lista de motores mientras esté activado.",
            "关闭：各引擎自行连接服务器。开启：它们的连接经由 Aether 引擎的本地代理——这条路径看起来就像普通 CDN 流量。开启期间 Aether 会从引擎列表中隐藏。"
        )
    val relayConnected: String
        get() = p(
            "Aether · connected",
            "اتر · متصل",
            "Эфир · подключён",
            "Aether · conectado",
            "Aether · 已连接"
        )
    val relayStarting: String
        get() = p(
            "Aether · connecting…",
            "اتر · در حال اتصال…",
            "Эфир · подключение…",
            "Aether · conectando…",
            "Aether · 连接中…"
        )
    val relayOff: String
        get() = p(
            "Aether · not connected",
            "اتر · قطع",
            "Эфир · не подключён",
            "Aether · desconectado",
            "Aether · 未连接"
        )
    val whatsNewTitle: String
        get() = p(
            "New: disguised dials and an Aether relay",
            "تازه‌ها: اتصال پنهان‌شده و واسطهٔ اتر",
            "Новое: замаскированные соединения и ретранслятор Aether",
            "Nuevo: conexiones disfrazadas y relé Aether",
            "新功能：伪装连接与 Aether 中继"
        )
    val whatsNewBody: String
        get() = p(
            "Two new switches live in Settings.\n\nNullDPI is on by default: every engine now dials its servers through a local core that disguises the first packet of each connection, so a filter cannot tell what the dial is. That alone revives engines whose servers were matched and cut before.\n\nThe Aether relay is off by default: when you turn it on, the Aether engine stops being a tunnel choice and becomes a relay all the other engines ride, sending their dials over Cloudflare's MASQUE edge — a path that looks like ordinary CDN traffic. The assistant takes one path at a time: pick NullDPI or the Aether relay, not both.\n\nA kill switch is there as well: with it on, a dropped tunnel never hands the device back to the bare network until the tunnel is back or you stop the connection.",
            "دو کلید جدید در تنظیمات است.\n\nNullDPI به‌صورت پیش‌فرض روشن است: هر موتور حالا سرورهایش را از داخل یک پروکسی محلی باز می‌کند که بستهٔ آغازین هر اتصال را ناهمگام می‌کند، تا فیلتر نتواند بفهمد اتصال چیست. همین به‌تنهایی موتورهایی را دوباره زنده می‌کند که سرورهایشان قبلاً شناسایی و قطع می‌شد.\n\nواسطهٔ اتر به‌صورت پیش‌فرض خاموش است: وقتی روشنش کنید، موتور اتر دیگر یک گزینهٔ تونل نیست و به واسطه‌ای تبدیل می‌شود که همهٔ موتورهای دیگر از آن عبور می‌کنند و باز کردن‌ها از لبهٔ MASQUE کلادفلر می‌رود؛ مسیری که شبیه ترافیک عادی CDN است. دستیار هر بار یک مسیر را می‌پذیرد: NullDPI یا واسطهٔ اتر، نه هر دو.\n\nکلید قطع اضطراری هم هست: با روشن بودنش، اگر تونل بیفتد دستگاه تا بازگشت تونل یا قطع دستی، هرگز به شبکهٔ بی‌پوشش برنمی‌گردد.",
            "В настройках два новых переключателя.\n\nNullDPI включён по умолчанию: каждый движок теперь набирает свои серверы через локальное ядро, которое маскирует первый пакет каждого соединения, чтобы фильтр не мог понять, что это за соединение. Одного этого достаточно, чтобы оживить движки, чьи серверы раньше распознавались и резались.\n\nРетранслятор Aether выключен по умолчанию: когда вы его включаете, движок Aether перестаёт быть выбором туннеля и становится ретранслятором, через который идут все остальные движки, отправляя их соединения через MASQUE-край Cloudflare — путь, похожий на обычный CDN-трафик. Помощник принимает один путь за раз: NullDPI или ретранслятор Aether, не оба.\n\nЕсть и kill switch: с ним упавший туннель никогда не возвращает устройство в открытую сеть, пока туннель не вернётся или вы не остановите соединение.",
            "Hay dos interruptores nuevos en Ajustes.\n\nNullDPI está activado por defecto: cada motor ahora marca sus servidores a través de un núcleo local que disfraza el primer paquete de cada conexión, para que un filtro no pueda saber qué es. Eso por sí solo revive motores cuyos servidores antes se reconocían y se cortaban.\n\nEl relé Aether está desactivado por defecto: al activarlo, el motor Aether deja de ser una opción de túnel y se convierte en un relé por el que pasan todos los demás motores, enviando sus conexiones por el borde MASQUE de Cloudflare — una ruta que parece tráfico normal de CDN. El asistente toma una ruta a la vez: NullDPI o el relé Aether, no ambos.\n\nTambién hay un kill switch: activado, un túnel caído nunca devuelve el dispositivo a la red abierta hasta que el túnel vuelva o detengas la conexión.",
            "设置中有两个新的开关。\n\nNullDPI 默认开启：每个引擎现在都通过一个本地核心连接其服务器，该核心会伪装每个连接的首个数据包，使过滤器无法识别这是什么连接。仅此一项就能让之前服务器被识别并切断的引擎恢复工作。\n\nAether 中继默认关闭：开启后，Aether 引擎不再是隧道选项，而成为所有其他引擎经过的中继，让它们的连接经由 Cloudflare 的 MASQUE 边缘出去——这条路径看起来就像普通 CDN 流量。助手一次只接受一条路径：NullDPI 或 Aether 中继，不能两者都用。\n\n此外还有 kill switch：开启后，隧道断开时设备绝不会回到无保护网络，直到隧道恢复或你手动断开。"
        )
    val whatsNewDontShow: String
        get() = p(
            "Don't show this again",
            "دوباره نشان داده نشود",
            "Больше не показывать",
            "No mostrar de nuevo",
            "不再显示"
        )
    val whatsNewGotIt: String
        get() = p(
            "Got it",
            "متوجه شدم",
            "Понятно",
            "Entendido",
            "知道了"
        )
}
