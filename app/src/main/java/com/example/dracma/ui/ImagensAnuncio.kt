package com.example.dracma.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import model.Anuncio
import model.Categoria

private const val DEMONSTRACAO_ANTERIOR = "https://api.dicebear.com/9.x/identicon/png?seed=Dracma"
private const val FONTE = "https://raw.githubusercontent.com/google/material-design-icons/master/png/"

// PNGs oficiais do Google Material Icons, Apache License 2.0.
private val demonstracoes = mapOf(
    Categoria.ENCANACAO to "maps/plumbing/materialicons/48dp/2x/baseline_plumbing_black_48dp.png",
    Categoria.ELETRICISTA to "maps/electrical_services/materialicons/48dp/2x/baseline_electrical_services_black_48dp.png",
    Categoria.ESTETICA to "places/spa/materialicons/48dp/2x/baseline_spa_black_48dp.png",
    Categoria.DOMESTICOS to "maps/cleaning_services/materialicons/48dp/2x/baseline_cleaning_services_black_48dp.png",
    Categoria.CONSTRUCAO to "action/build/materialicons/48dp/2x/baseline_build_black_48dp.png",
    Categoria.OUTROS to "maps/miscellaneous_services/materialicons/48dp/2x/baseline_miscellaneous_services_black_48dp.png"
).mapValues { (_, caminho) -> FONTE + caminho }

internal fun imagemDemonstracao(categoria: Categoria): String = demonstracoes.getValue(categoria)

internal fun imagemExibidaDoAnuncio(url: String?, categoria: Categoria): String? =
    if (url == DEMONSTRACAO_ANTERIOR) imagemDemonstracao(categoria) else url

@Composable
internal fun ImagemAnuncio(anuncio: Anuncio, tamanho: Dp, borda: Dp = 3.dp) {
    val categoria = anuncio.servico.categoria
    val url = imagemExibidaDoAnuncio(anuncio.imagemUrl, categoria)
    AvatarPadrao(
        tamanho = tamanho,
        imagem = url,
        iconePadrao = iconeDaCategoria(categoria),
        fundo = RoxoBotao,
        borda = borda,
        iconeRemoto = url != null && url in demonstracoes.values
    )
}
