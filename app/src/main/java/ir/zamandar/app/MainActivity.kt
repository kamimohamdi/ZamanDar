package ir.zamandar.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.zamandar.app.ui.ZamanRoot

/**
 * Activity اصلی برنامه «زمان‌دار».
 * تمام وضعیت برنامه در [ZamanViewModel] نگهداری می‌شود و ریشه رابط کاربری در [ZamanRoot] قرار دارد.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: ZamanViewModel = viewModel()
            ZamanRoot(vm)
        }
    }
}
