package com.kebabcart.pos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Ink = Color(0xFF16191D)
val Paper = Color(0xFFF2F3F5)
val Accent = Color(0xFFA8390B)
val AccentSoft = Color(0xFFFBE9E1)
val Go = Color(0xFF14663A)
val Danger = Color(0xFFA11D1D)
val Muted = Color(0xFF565D66)
val Line = Color(0xFFC9CED5)

@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Accent,
    enabled: Boolean = true,
) = Button(
    onClick = onClick, enabled = enabled, modifier = modifier.height(64.dp),
    shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = color),
) { Text(text, fontSize = 20.sp, fontWeight = FontWeight.Bold) }

/** Selectable or plain bordered button. */
@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) = Button(
    onClick = onClick, modifier = modifier,
    shape = RoundedCornerShape(10.dp),
    border = BorderStroke(2.dp, if (selected) Accent else Line),
    colors = ButtonDefaults.buttonColors(containerColor = if (selected) AccentSoft else Color.White, contentColor = Ink),
) { Text(text, fontSize = 17.sp) }

@Composable
fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    number: Boolean = false,
    secret: Boolean = false,
) = OutlinedTextField(
    value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true, modifier = modifier,
    keyboardOptions = KeyboardOptions(
        keyboardType = if (secret) KeyboardType.NumberPassword else if (number) KeyboardType.Number else KeyboardType.Text
    ),
    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
)
