package com.example.autotallerapp.ui.navigation

object Rutas {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val REGISTRO = "registro"
    const val RECUPERAR = "recuperar"
    const val INICIO = "inicio"
    const val PENDIENTE = "pendiente"

    const val CLIENTES = "clientes"
    const val AUTOMOVILES = "automoviles"
    const val ORDENES = "ordenes"
    const val NUEVA_ORDEN = "nueva_orden"
    const val BITACORA = "bitacora"
    const val TECNICOS = "tecnicos"
    const val DIAGNOSTICO_IA = "diagnostico_ia"
    const val ASISTENTE_IA = "asistente_ia"
    const val USUARIOS = "usuarios"
    const val INDICADORES = "indicadores"
    const val CATALOGOS = "catalogos"
    const val PERFIL = "perfil"

    //Automovil
    const val NUEVO_AUTOMOVIL = "nuevo_automovil/{clienteId}"
    const val ESCANER_PLACA = "escaner_placa"

    fun rutaNuevoAutomovil(clienteId: String) = "nuevo_automovil/$clienteId"

    //Automovil-Cliente
    const val AUTOMOVILES_CLIENTE = "automoviles_cliente/{clienteId}"

    fun rutaAutomovilesCliente(clienteId: String) = "automoviles_cliente/$clienteId"

    // Orden de servicio (HU05)
    const val NUEVA_ORDEN_AUTOMOVIL = "nueva_orden/{clienteId}/{automovilId}"
    const val CAPTURA_FOTO = "captura_foto"

    fun rutaNuevaOrden(clienteId: String, automovilId: String) =
        "nueva_orden/$clienteId/$automovilId"

    const val NUEVA_OST_CLIENTE = "nueva_ost_cliente"

    const val ASIGNAR_TECNICO = "asignar_tecnico/{ordenId}"
    fun rutaAsignarTecnico(ordenId: String) = "asignar_tecnico/$ordenId"

    // Diagnostico con IA (HU09)
    const val DIAGNOSTICO_ORDEN = "diagnostico_ia/{ordenId}"
    fun rutaDiagnosticoOrden(ordenId: String) = "diagnostico_ia/$ordenId"

    // Informe tecnico y cierre de la OST (HU08)
    const val ORDENES_POR_CERRAR = "ordenes_por_cerrar"
    const val INFORME_TECNICO = "informe_tecnico/{ordenId}"

    fun rutaInformeTecnico(ordenId: String) = "informe_tecnico/$ordenId"

    // Comprobante PDF con QR (HU10)
    const val COMPROBANTE = "comprobante/{ordenId}"

    fun rutaComprobante(ordenId: String) = "comprobante/$ordenId"
    const val ESCANEAR_OST = "escanear_ost"
}
