package com.example.dracma.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import data.FotosLocais
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Moeda Drac: círculo com "$" (usada no chip de saldo)
@Composable
fun MoedaDrac(tamanho: Dp = 24.dp) {
    Box(
        modifier = Modifier
            .size(tamanho)
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "\$",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (tamanho.value * 0.55f).sp
        )
    }
}

// Foto padrão: círculo com o desenho de uma pessoa
@Composable
fun AvatarPadrao(
    tamanho: Dp,
    imagem: Any? = null,
    iconePadrao: ImageVector = Icons.Filled.Person,
    fundo: Color = Color.Transparent,
    borda: Dp = 3.dp,
    iconeRemoto: Boolean = false
) {
    val contexto = LocalContext.current
    val modelo = remember(contexto, imagem) {
        if (imagem is String) FotosLocais.modelo(contexto, imagem) else imagem
    }
    var carregando by remember(modelo) { mutableStateOf(modelo != null) }
    var carregada by remember(modelo) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(tamanho)
            .clip(CircleShape)
            .background(fundo)
            .then(if (borda > 0.dp) Modifier.border(borda, Color.White, CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        if (!carregada) {
            Icon(
                imageVector = iconePadrao,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(tamanho * 0.6f)
            )
        }
        if (modelo != null) {
            AsyncImage(
                model = modelo,
                contentDescription = null,
                modifier = Modifier.matchParentSize().padding(if (iconeRemoto) tamanho * 0.15f else 0.dp),
                contentScale = if (iconeRemoto) ContentScale.Fit else ContentScale.Crop,
                colorFilter = if (iconeRemoto) ColorFilter.tint(Color.White) else null,
                onLoading = { carregando = true },
                onSuccess = {
                    carregada = true
                    carregando = false
                },
                onError = {
                    carregada = false
                    carregando = false
                }
            )
        }
        if (carregando) {
            CircularProgressIndicator(Modifier.size(tamanho / 3), color = Color.White, strokeWidth = 2.dp)
        }
    }
}

// "Escolher foto" com ícone de câmera
@Composable
fun EscolherFoto(rotulo: String, aoEscolher: (Uri) -> Unit, habilitado: Boolean = true) {
    val seletor = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) aoEscolher(uri)
    }
    Row(
        modifier = Modifier.clickable(enabled = habilitado) {
            seletor.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(rotulo, color = Color.White, fontSize = 12.sp)
        Spacer(Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Filled.CameraAlt,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
    }
}

// Nota do anúncio: estrela + número, ou "Sem avaliações" quando ainda não tem nota
@Composable
fun NotaAnuncio(nota: Double, cor: Color = Color.White.copy(alpha = 0.7f)) {
    if (nota == 0.0) {
        Text("Sem avaliações", color = cor, fontSize = 12.sp)
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Star,
                contentDescription = null,
                tint = Color(0xFFFFB300),
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(formatarNota(nota), color = cor, fontSize = 12.sp)
        }
    }
}