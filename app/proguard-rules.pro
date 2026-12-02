# Сильнее запутываем код: всё в один пакет без имён
-repackageclasses ''
-allowaccessmodification
-overloadaggressively

# Bouncy Castle: используем только Argon2 из лёгкого API
-dontwarn org.bouncycastle.**
-dontwarn javax.naming.**

# Убираем отладочные логи из релиза
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}
