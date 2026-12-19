# Tasas: sin reflexión ni dependencias externas, R8 puede optimizar todo.
-repackageclasses ''
-allowaccessmodification
-overloadaggressively

# Elimina cualquier log en release.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}
