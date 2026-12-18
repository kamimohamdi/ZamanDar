pluginManagement {
    repositories {
        // آینه گوگل فقط برای گروه‌های اندرویدی/گوگلی؛ بقیه از مخزن مرکزی گرفته می‌شود
        // تا خطای ۵۰۲ آینه برای آرتیفکت‌های کاتلین کل بیلد را نشکند.
        maven("https://maven.aliyun.com/repository/google") {
            content {
                includeGroupByRegex("androidx(\\..*)?")
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("com\\.google(\\..*)?")
            }
        }
        gradlePluginPortal()
        mavenCentral()
        google()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven("https://maven.aliyun.com/repository/google") {
            content {
                includeGroupByRegex("androidx(\\..*)?")
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("com\\.google(\\..*)?")
            }
        }
        mavenCentral()
        google()
    }
}
rootProject.name = "ZamanDar"
include(":app", ":core:design-system", ":core:domain", ":core:data", ":feature:home", ":feature:composer",
    ":feature:ledgers", ":feature:calendar", ":feature:reminders", ":feature:settings")
