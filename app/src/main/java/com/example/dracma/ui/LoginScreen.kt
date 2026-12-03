package com.example.dracma.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dracma.R
import com.example.dracma.AuthViewModel
import com.example.dracma.EstadoAutenticacao

@Composable
internal fun LoginScreen(
    auth: AuthViewModel, estado: EstadoAutenticacao, onCadastro: () -> Unit
) {
    BackHandler(enabled = estado.ocupada) {}
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var recuperar by remember { mutableStateOf(false) }
    var migrar by remember { mutableStateOf(false) }
    val autenticando = estado.ocupada

    if (recuperar) {
        DialogoRecuperarSenha(email, estado, auth::recuperarSenha) {
            recuperar = false
            auth.limparMensagens()
        }
    }
    if (migrar) {
        DialogoMigrarConta(email, criarConta = true, estado = estado,
            onCriar = auth::criarContaParaMigracao, onVincular = auth::vincularPerfil) {
            migrar = false
            auth.limparMensagens()
        }
    }

    val camposCores = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Color.Black,
        unfocusedBorderColor = Color.Black,
        focusedTextColor = Color.Black,
        unfocusedTextColor = Color.Black
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding()
    ) {
        // Cabeçalho escuro com a logo do Dracma
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(bottomEnd = 140.dp))
                .background(FundoEscuro),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_dracma),
                contentDescription = "Logo do Dracma",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(200.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                placeholder = { Text("Email") },
                leadingIcon = {
                    Icon(Icons.Filled.Email, contentDescription = null, tint = RoxoBotao)
                },
                singleLine = true,
                shape = CircleShape,
                colors = camposCores,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = senha,
                onValueChange = { senha = it },
                placeholder = { Text("Senha") },
                leadingIcon = {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = RoxoBotao)
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                shape = CircleShape,
                colors = camposCores,
                modifier = Modifier.fillMaxWidth()
            )

            if (auth.modoLocal) {
                Text("Demonstração local · Firebase ainda não configurado", color = Color.DarkGray, fontSize = 13.sp)
            }

            estado.erro?.takeUnless { recuperar || migrar }?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = CorErroFundoClaro)
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = { auth.entrar(email, senha) },
                enabled = !autenticando,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = RoxoBotao),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                if (autenticando) CircularProgressIndicator(Modifier.size(24.dp))
                else Text("Fazer Login", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text("Ainda não tem uma conta?", color = Color.Gray, fontSize = 13.sp)
                TextButton(onClick = onCadastro, enabled = !autenticando) {
                    Text("Cadastre-se aqui", color = RoxoBotao, fontSize = 13.sp)
                }
            }
            if (!auth.modoLocal) {
                TextButton(onClick = {
                    auth.limparMensagens()
                    recuperar = true
                }, enabled = !autenticando) { Text("Esqueci minha senha", color = RoxoBotao) }
                TextButton(onClick = {
                    auth.limparMensagens()
                    migrar = true
                }, enabled = !autenticando) { Text("Migrar conta local", color = RoxoBotao) }
            }
        }
    }
}