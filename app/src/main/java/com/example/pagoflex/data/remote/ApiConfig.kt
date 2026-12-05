package com.example.pagoflex.data.remote

object ApiConfig {
    /** true = emulador de Android Studio; false = celular fisico. */
    private const val USAR_EMULADOR = true

    private const val HOST_EMULADOR = "10.0.2.2"

    /** IP de tu PC en la red WiFi (ejecuta ipconfig y busca "IPv4"). */
    private const val HOST_CELULAR = "192.168.1.100"

    private const val PUERTO_GATEWAY = 8080

    val BASE_URL: String =
        "http://${if (USAR_EMULADOR) HOST_EMULADOR else HOST_CELULAR}:$PUERTO_GATEWAY/"

    /*
    public const val BASE_URL = ""

     */
}
