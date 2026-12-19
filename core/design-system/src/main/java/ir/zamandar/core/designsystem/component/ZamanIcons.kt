package ir.zamandar.core.designsystem.component

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * مجموعه آیکون‌های برنامه. برای آیکون‌های مفهومی از مسیرهای برداری خطی اختصاصی استفاده شده
 * (به سبک خط‌های نرم و گرد Phosphor/Lucide) و برای آیکون‌های پایه از material-icons-core.
 */
object ZamanIcons {
    private fun line(name: String, pathData: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f
        )
        builder.addPath(
            pathData = addPathNodes(pathData),
            fill = null,
            stroke = SolidColor(Color(0xFF000000)),
            strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        )
        return builder.build()
    }

    val Ledger: ImageVector by lazy { line("ledger", "M5,4 H19 Q20,4 20,5 V19 Q20,20 19,20 H5 Q4,20 4,19 V5 Q4,4 5,4 Z M8,8.5 H16 M8,12 H16 M8,15.5 H13") }
    val Wallet: ImageVector by lazy { line("wallet", "M19,7 H5 Q3,7 3,9 V17 Q3,19 5,19 H19 Q21,19 21,17 V11 Q21,9 19,9 H17 M19,7 L17,4.5 Q16.5,4 15.5,4 L6,5 M16.5,14 L16.7,14") }
    val Coins: ImageVector by lazy { line("coins", "M12,12 Q12,9 8.5,9 Q5,9 5,12 Q5,15 8.5,15 Q12,15 12,12 Z M8.5,6 Q12,6 15,7.3 M8.5,18 Q12,18 14.4,16.6 M18.9,8.8 Q22,10.1 22,13 Q22,16 18.5,16 M18.5,7 Q15,7 13.2,8.5 M6.5,21 Q3,20.8 3,18 Q3,16.1 5.3,15.4") }
    val Layers: ImageVector by lazy { line("layers", "M12,3 L21,8 L12,13 L3,8 Z M3,12.5 L12,17.5 L21,12.5 M3,16.5 L12,21.5 L21,16.5") }
    val Car: ImageVector by lazy { line("car", "M4,13 L5.2,9 Q5.6,7.5 7.2,7.5 H16.8 Q18.4,7.5 18.8,9 L20,13 M3,13 H6 M18,13 H21 V17 H18.5 M5.5,17 H3 V13 M5.5,17 H18.5 M6.5,17 Q6.5,20 8.5,20 Q10.5,20 10.5,17 M13.5,17 Q13.5,20 15.5,20 Q17.5,20 17.5,17 M6.5,11.3 H17.5") }
    val Notebook: ImageVector by lazy { line("notebook", "M6,3.5 H18 Q19,3.5 19,4.5 V19.5 Q19,20.5 18,20.5 H6 Q5,20.5 5,19.5 V4.5 Q5,3.5 6,3.5 Z M5,8 H3 M5,12 H3 M5,16 H3 M9,8 H15 M9,12 H15 M9,16 H12.5") }
    val Clock: ImageVector by lazy { line("clock", "M12,2.8 Q21.2,2.8 21.2,12 Q21.2,21.2 12,21.2 Q2.8,21.2 2.8,12 Q2.8,2.8 12,2.8 Z M12,7 V12 L15.5,14") }
    val Hourglass: ImageVector by lazy { line("hourglass", "M6,3 H18 M6,21 H18 M7,3 Q7,9 12,12 Q17,9 17,3 M7,21 Q7,15 12,12 Q17,15 17,21 M10,18 H14") }
    val Pin: ImageVector by lazy { line("pin", "M9,3.5 H15 L14,9.5 L17.5,13 H6.5 L10,9.5 Z M12,13 V21") }
    val Paperclip: ImageVector by lazy { line("paperclip", "M15.4,7.6 L8.3,14.7 Q6.7,16.3 8.3,17.9 Q9.9,19.5 11.5,17.9 L19.6,9.8 Q22.6,6.8 19.6,3.8 Q16.6,0.8 13.6,3.8 L5,12.4 Q1,16.4 5,20.4 Q8,23.4 11,20.4") }
    val Pencil: ImageVector by lazy { line("pencil", "M4,20 L4.8,16 L16.2,4.6 Q17.2,3.6 18.2,4.6 L19.4,5.8 Q20.4,6.8 19.4,7.8 L8,19.2 Z") }
    val Vault: ImageVector by lazy { line("vault", "M5,3 H19 Q21,3 21,5 V17 Q21,19 19,19 H5 Q3,19 3,17 V5 Q3,3 5,3 Z M12,7 Q16,7 16,11 Q16,15 12,15 Q8,15 8,11 Q8,7 12,7 Z M12,10.2 V11.8 M9,19 V21 M15,19 V21") }
    val Chart: ImageVector by lazy { line("chart", "M5,20 V12 H8.5 V20 Z M10.5,20 V4 H14 V20 Z M16,20 V9 H19.5 V20 Z") }
    val Palette: ImageVector by lazy { line("palette", "M12,3 Q21,3 21,12 Q21,19 14,19 Q11,19 12.5,16 Q14,13 10,13 Q3,13 3,9 Q3,3 12,3 Z M7.5,10.5 L7.7,10.5 M10,6.5 L10.2,6.5 M14.5,6.8 L14.7,6.8 M18,10.2 L18.2,10.2") }
    val Fingerprint: ImageVector by lazy { line("fingerprint", "M12,11 Q9,13 8,18 M9,7 Q12,4.8 15,7 Q17,9 16,15 M12,11 Q14,14 13,20 M6,9 Q7,3.5 12,3.5 Q18,3.5 19,9 Q20,13 18.5,16 M5,14 Q6,18 5,20 M10,11 L10.2,11") }
    val Translate: ImageVector by lazy { line("translate", "M3,5 H12 M7.5,3 V5 M10.5,5 Q9,11 3,14 M5.5,7.5 Q7,11 12,13 M13,20 L18,8 L23,20 M14.8,16 H21.2") }
    val Shield: ImageVector by lazy { line("shield", "M12,2.8 L20,6 V11.5 Q20,17 12,21 Q4,17 4,11.5 V6 Z M8.5,11.8 L11,14.3 L15.8,9.5") }
    val Cloud: ImageVector by lazy { line("cloud", "M6.5,19 Q2,19 2,15.2 Q2,11.8 5.5,11.3 Q6.3,5.5 11.5,5.5 Q16.3,5.5 17.2,10.8 Q22,10.6 22,15 Q22,19 18,19 Z") }
    val Book: ImageVector by lazy { line("book", "M12,6 Q8,3 3,4 V19 Q8,18 12,21 Q16,18 21,19 V4 Q16,3 12,6 Z M12,6 V21") }
    val Sparkle: ImageVector by lazy { line("sparkle", "M12,2.5 Q13,10 21.5,12 Q13,14 12,21.5 Q11,14 2.5,12 Q11,10 12,2.5 Z M19,3 V6 M17.5,4.5 H20.5") }
    val Download: ImageVector by lazy { line("download", "M12,3 V15 M7,10.5 L12,15.5 L17,10.5 M4,20 H20") }
    val Upload: ImageVector by lazy { line("upload", "M12,16 V4 M7,8.5 L12,3.5 L17,8.5 M4,20 H20") }
    val Table: ImageVector by lazy { line("table", "M4,4 H20 V20 H4 Z M4,9.5 H20 M4,15 H20 M9.5,4 V20") }
    val Checklist: ImageVector by lazy { line("checklist", "M3,6.5 L5,8.5 L8.5,4.5 M11,6.5 H21 M3,13 L5,15 L8.5,11 M11,13 H21 M3.5,19 L5.5,21 L9,17 M11,19.5 H21") }

    /** نگاشت نام رشته‌ای به آیکون؛ برای انتخاب کاربر و قالب‌های آماده */
    fun forName(name: String?): ImageVector = when (name) {
        "wallet" -> Wallet
        "coins" -> Coins
        "car" -> Car
        "layers" -> Layers
        "book" -> Book
        "notebook" -> Notebook
        "home" -> Icons.Filled.Home
        "work" -> Icons.Filled.Build
        "school" -> Icons.AutoMirrored.Filled.List
        "heart", "pills", "favorite" -> Icons.Filled.Favorite
        "food" -> Icons.Filled.ShoppingCart
        "flight", "send" -> Icons.AutoMirrored.Filled.Send
        "gift" -> Icons.Filled.ThumbUp
        "phone" -> Icons.Filled.Phone
        "flag" -> Icons.Filled.Star
        "schedule", "clock" -> Clock
        "edit", "pencil" -> Pencil
        "search" -> Icons.Filled.Search
        "lock" -> Icons.Filled.Lock
        "star" -> Icons.Filled.Star
        "chart" -> Chart
        "palette" -> Palette
        else -> Sparkle
    }
}
