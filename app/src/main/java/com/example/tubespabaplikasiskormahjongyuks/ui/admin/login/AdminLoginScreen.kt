package com.example.tubespabaplikasiskormahjongyuks.ui.admin.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.tubespabaplikasiskormahjongyuks.ui.components.MahjongTileLogo
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Gold
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.InkDark
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.Jade
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.JadeDeep
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.JadeLight
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.PureWhite
import com.example.tubespabaplikasiskormahjongyuks.ui.theme.TubesPABAplikasiSkorMahjongyuksTheme

private val EmailPattern = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

@Composable
fun AdminLoginScreen(
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }

    val emailError = when {
        !submitted -> null
        email.isBlank() -> "Email wajib diisi"
        !EmailPattern.matches(email.trim()) -> "Format email tidak valid"
        else -> null
    }
    val passwordError = when {
        !submitted -> null
        password.isBlank() -> "Password wajib diisi"
        password.length < 6 -> "Password minimal 6 karakter"
        else -> null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(JadeDeep, Jade, JadeLight)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(48.dp))
            MahjongTileLogo(width = 76.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Mahjongyuks",
                style = MaterialTheme.typography.displaySmall,
                color = PureWhite,
            )
            Text(
                text = "Panel Admin · Hong Kong Style",
                style = MaterialTheme.typography.labelLarge,
                color = Gold,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(36.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = true),
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                color = MaterialTheme.colorScheme.background,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Masuk sebagai Admin",
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkDark,
                    )
                    Text(
                        text = "Kelola event, pemain, dan skor pertandingan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        singleLine = true,
                        isError = emailError != null,
                        supportingText = emailError?.let { { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            TextButton(onClick = { showPassword = !showPassword }) {
                                Text(if (showPassword) "Sembunyi" else "Lihat")
                            }
                        },
                        singleLine = true,
                        isError = passwordError != null,
                        supportingText = passwordError?.let { { Text(it) } },
                        visualTransformation = if (showPassword) VisualTransformation.None
                        else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors(),
                    )

                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            submitted = true
                            val valid = email.isNotBlank() &&
                                EmailPattern.matches(email.trim()) &&
                                password.length >= 6
                            if (valid) onLoginSuccess()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Jade,
                            contentColor = PureWhite,
                        ),
                    ) {
                        Text("Masuk", style = MaterialTheme.typography.titleMedium)
                    }

                    Text(
                        text = "Khusus panitia Mahjongyuks. Pemain dan pengunjung masuk lewat halaman pengguna.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Jade,
    focusedLabelColor = Jade,
    cursorColor = Jade,
    focusedLeadingIconColor = Jade,
    unfocusedContainerColor = PureWhite,
    focusedContainerColor = PureWhite,
)

@Preview(showSystemUi = true)
@Composable
private fun AdminLoginPreview() {
    TubesPABAplikasiSkorMahjongyuksTheme {
        AdminLoginScreen(onLoginSuccess = {})
    }
}
