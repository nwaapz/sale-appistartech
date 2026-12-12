package com.salesclient.payamesh

import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Orange = Color(0xFFFF7412)
private val OrangeDark = Color(0xFFF3470A)
private val CardColor = Color(0xFFFFF7F2)
private val TextDark = Color(0xFF292D32)
private val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold),
)

@Composable
fun LoginScreen(onLoggedIn: (SalesUser) -> Unit) {
    val context = LocalContext.current
    val repository = remember { SalesAuthRepository(context) }
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    var passwordVisible by remember { mutableStateOf(false) }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    fun submit() {
        if (loading) return
        errorMessage = null
        loading = true
        scope.launch {
            repository.login(username, password).fold(
                onSuccess = onLoggedIn,
                onFailure = { errorMessage = it.message ?: "ورود ناموفق بود" },
            )
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        repository.restoreSession().getOrNull()?.let(onLoggedIn)
    }

    CompositionLocalProvider(LocalTextStyle provides LocalTextStyle.current.copy(fontFamily = Vazirmatn)) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(Brush.linearGradient(listOf(Color(0xFFFF9714), OrangeDark))),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.92f)
                .height(110.dp)
                .rotate(-28f)
                .background(Color(0xFFFFA629).copy(alpha = 0.55f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .fillMaxWidth(0.9f)
                .height(70.dp)
                .rotate(-18f)
                .background(Color(0xFFFFA629).copy(alpha = 0.48f)),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 30.dp, vertical = if (keyboardVisible) 8.dp else 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (keyboardVisible) Arrangement.Bottom else Arrangement.Top,
        ) {
            if (!keyboardVisible) {
                Image(
                    painter = painterResource(R.drawable.logo),
                    contentDescription = "StarTech Automotive Parts",
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    contentScale = ContentScale.Fit,
                )
                Spacer(Modifier.height(22.dp))
            }

            BoxWithConstraints {
                Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(14.dp, RoundedCornerShape(34.dp))
                        .background(CardColor, RoundedCornerShape(34.dp))
                        .padding(horizontal = 24.dp, vertical = if (keyboardVisible) 18.dp else 20.dp),
                ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!keyboardVisible) {
                            Text("پرتال نمایندگان", color = TextDark, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(20.dp))
                        }
                        AuthField(username, { username = it }, "نام کاربری", { Icon(Icons.Outlined.Person, null) }, KeyboardType.Ascii)
                        Spacer(Modifier.height(16.dp))
                        AuthField(
                            password,
                            { password = it },
                            "رمز عبور",
                            {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(if (passwordVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff, "نمایش رمز عبور")
                                }
                            },
                            KeyboardType.Password,
                            password = !passwordVisible,
                            onDone = ::submit,
                        )
                        if (errorMessage != null) {
                            Text(errorMessage.orEmpty(), color = MaterialTheme.colorScheme.error, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                        }
                        Spacer(Modifier.height(if (keyboardVisible) 16.dp else 20.dp))
                        Button(
                            onClick = {
                                if (username.isBlank() || password.isEmpty()) {
                                    errorMessage = "نام کاربری و رمز عبور الزامی است"
                                } else {
                                    submit()
                                }
                            },
                            enabled = !loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(
                                    Brush.verticalGradient(listOf(Color(0xFFFF7908), Color(0xFFF0440A))),
                                    RoundedCornerShape(20.dp),
                                ),
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                            ),
                        ) {
                            if (loading) CircularProgressIndicator(Modifier.size(24.dp), color = Color.White)
                            else {
                                Text("ورود", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(12.dp))
                                LoginArrowIcon()
                            }
                        }
                        if (!keyboardVisible) {
                            Spacer(Modifier.height(14.dp))
                            Text("نسخه ${BuildConfig.VERSION_NAME}", color = Color(0xFF8B7D76), fontSize = 12.sp)
                        }
                    }
                }
                }
                if (!keyboardVisible) {
                    Spacer(Modifier.height(18.dp))
                    Image(
                        painter = painterResource(R.drawable.startech_automotive_belts_and_pulleys),
                        contentDescription = "StarTech automotive belts and pulleys",
                        modifier = Modifier
                            .fillMaxWidth(0.8f)
                            .aspectRatio(1.5f)
                            .clip(RoundedCornerShape(28.dp)),
                        contentScale = ContentScale.Fit,
                    )
                }
                if (!keyboardVisible) {
                    Spacer(Modifier.height(this@BoxWithConstraints.maxHeight * 0.30f))
                }
                }
            }
        }
    }
    }
}

@Composable
private fun LoginArrowIcon() {
    Canvas(Modifier.size(34.dp)) {
        val stroke = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
        val centerY = size.height / 2f
        drawLine(Color.White, Offset(2.dp.toPx(), centerY), Offset(size.width * 0.62f, centerY), strokeWidth = stroke.width, cap = stroke.cap)
        drawLine(Color.White, Offset(size.width * 0.45f, centerY - 7.dp.toPx()), Offset(size.width * 0.62f, centerY), strokeWidth = stroke.width, cap = stroke.cap)
        drawLine(Color.White, Offset(size.width * 0.45f, centerY + 7.dp.toPx()), Offset(size.width * 0.62f, centerY), strokeWidth = stroke.width, cap = stroke.cap)
        drawLine(Color.White, Offset(size.width * 0.62f, 4.dp.toPx()), Offset(size.width - 3.dp.toPx(), 4.dp.toPx()), strokeWidth = stroke.width, cap = stroke.cap)
        drawLine(Color.White, Offset(size.width - 3.dp.toPx(), 4.dp.toPx()), Offset(size.width - 3.dp.toPx(), size.height - 4.dp.toPx()), strokeWidth = stroke.width, cap = stroke.cap)
        drawLine(Color.White, Offset(size.width - 3.dp.toPx(), size.height - 4.dp.toPx()), Offset(size.width * 0.62f, size.height - 4.dp.toPx()), strokeWidth = stroke.width, cap = stroke.cap)
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: @Composable () -> Unit,
    keyboardType: KeyboardType,
    password: Boolean = false,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        trailingIcon = icon,
        singleLine = true,
        textStyle = TextStyle(fontSize = 18.sp, color = Color.Black),
        shape = RoundedCornerShape(20.dp),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default),
        keyboardActions = KeyboardActions(onDone = { onDone?.invoke() }),
    )
}
