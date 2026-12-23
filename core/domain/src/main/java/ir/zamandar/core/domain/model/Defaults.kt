package ir.zamandar.core.domain.model

/**
 * قالب‌های آماده نسخه ۱. هر «دفتر» فقط یک قالب با فیلدهای نوع‌دار است؛
 * کاربر بدون کدنویسی دفتر دلخواهش را روی همین موتور می‌سازد.
 */
object BuiltInTemplates {
    const val EXPENSES = "builtin-expenses"
    const val INCOME = "builtin-income"
    const val INCOME_SOURCES = "builtin-income-sources"
    const val CAR_SERVICE = "builtin-car-service"
    const val LOANS = "builtin-loans"

    val all: List<Template> = listOf(
        Template(
            id = EXPENSES, name = "هزینه‌های روزانه", icon = "wallet", colorHex = "#E0715A",
            description = "هر خرید یا هزینه را با مبلغ، دسته و روش پرداخت ثبت کن",
            isBuiltIn = true, sortOrder = 0,
            fields = listOf(
                FieldDef("amount", "مبلغ", FieldType.MONEY, unit = "تومان", required = true),
                FieldDef("category", "دسته", FieldType.SELECT, options = listOf("خوراک", "حمل‌ونقل", "قبوض", "خرید خانه", "سلامت", "تفریح", "آموزش", "سایر")),
                FieldDef("payment", "روش پرداخت", FieldType.SELECT, options = listOf("نقدی", "کارت بانکی", "کارت به کارت", "اعتباری", "سایر")),
                FieldDef("store", "فروشنده / محل", FieldType.TEXT),
                FieldDef("note", "توضیح", FieldType.LONG_TEXT)
            )
        ),
        Template(
            id = INCOME, name = "درآمدها", icon = "coins", colorHex = "#2E9D6A",
            description = "دریافتی‌ها را با منبع، مبلغ و وضعیت ثبت کن",
            isBuiltIn = true, sortOrder = 1,
            fields = listOf(
                FieldDef("amount", "مبلغ", FieldType.MONEY, unit = "تومان", required = true),
                FieldDef("source", "منبع درآمد", FieldType.SELECT, options = listOf("حقوق", "فریلنس", "فروش", "سود سرمایه", "هدیه", "سایر")),
                FieldDef("status", "وضعیت دریافت", FieldType.SELECT, options = listOf("دریافت شد", "در انتظار", "جزئی")),
                FieldDef("method", "روش دریافت", FieldType.TEXT),
                FieldDef("note", "توضیح", FieldType.LONG_TEXT)
            )
        ),
        Template(
            id = INCOME_SOURCES, name = "منابع درآمد", icon = "layers", colorHex = "#2F80ED",
            description = "منبع‌های درآمدی‌ات را بشناس و رشدشان را دنبال کن",
            isBuiltIn = true, sortOrder = 2,
            fields = listOf(
                FieldDef("type", "نوع", FieldType.SELECT, options = listOf("فعال", "نیمه‌فعال", "غیرفعال", "سرمایه‌گذاری", "مهارتی")),
                FieldDef("expected", "درآمد ماهانه هدف", FieldType.MONEY, unit = "تومان"),
                FieldDef("actual", "درآمد ماهانه واقعی", FieldType.MONEY, unit = "تومان"),
                FieldDef("stability", "پایداری", FieldType.PERCENT),
                FieldDef("notes", "توضیحات و برنامه رشد", FieldType.LONG_TEXT)
            )
        ),
        Template(
            id = CAR_SERVICE, name = "خودرو", icon = "car", colorHex = "#8A63D2",
            description = "تاریخچه تعمیرات، سرویس دوره‌ای و هزینه‌های خودرو",
            isBuiltIn = true, sortOrder = 3,
            fields = listOf(
                FieldDef("car", "نام / پلاک خودرو", FieldType.TEXT, required = true, hint = "مثلاً پژو ۲۰۶"),
                FieldDef("kind", "نوع کار", FieldType.SELECT, options = listOf("سرویس دوره‌ای", "تعمیر موتور", "ترمز", "لاستیک", "برق", "بدنه", "قطعات", "معاینه فنی", "سایر")),
                FieldDef("km", "کارکرد (کیلومتر)", FieldType.NUMBER, unit = "کیلومتر"),
                FieldDef("cost", "هزینه", FieldType.MONEY, unit = "تومان"),
                FieldDef("shop", "تعمیرگاه / فروشنده", FieldType.TEXT),
                FieldDef("nextKm", "سرویس بعدی (کیلومتر)", FieldType.NUMBER, unit = "کیلومتر")
            )
        ),
        Template(
            id = LOANS, name = "وام‌ها", icon = "coins", colorHex = "#1E9BB8",
            description = "مدیریت هوشمند وام‌ها، اقساط و یادآورهای پرداخت",
            isBuiltIn = true, sortOrder = 4, kind = "loan", folder = "مالی"
        )
    )
    fun find(id: String?): Template? = all.firstOrNull { it.id == id }
}

/** آیکون‌های قابل انتخاب کاربر برای زمان‌دار */
object Icons {
    val choices = listOf(
        "note" to "یادداشت", "star" to "ستاره", "heart" to "قلب", "wallet" to "هزینه", "coins" to "درآمد",
        "car" to "خودرو", "home" to "خانه", "work" to "کار", "book" to "کتاب", "school" to "آموزش",
        "pills" to "سلامت", "food" to "غذا", "flight" to "سفر", "gift" to "هدیه", "phone" to "تماس",
        "flag" to "هدف", "wallet" to "پرداخت", "layers" to "منابع", "schedule" to "قرار", "edit" to "نوشته"
    ).distinctBy { it.first }
}

/** رنگ‌های پیشنهادی برای زمان‌دار */
object Palette {
    val colors = listOf(
        "#6C5CE7", "#2F80ED", "#2E9D6A", "#E0715A", "#E0A128", "#D6538A",
        "#8A63D2", "#1E9BB8", "#5C6B7A", "#B5483A", "#3D8B5E", "#C98015"
    )
}
