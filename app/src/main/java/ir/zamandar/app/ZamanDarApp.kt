package ir.zamandar.app

import android.app.Application

/**
 * کلاس Application برنامه «زمان‌دار».
 * در اینجا فقط زیرساخت‌های سبک (پایگاه داده رمزنگاری‌شده، زمان‌بند یادآورها) راه‌اندازی می‌شوند
 * تا اولین فریم رابط کاربری سریع نمایش داده شود.
 */
class ZamanDarApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ir.zamandar.core.data.db.ZamanDarDatabase.initLibrary()
    }
}
