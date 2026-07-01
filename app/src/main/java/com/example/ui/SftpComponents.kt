package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SftpProfile

// Pure Black Palette constants for easy UI building
val PitchBlack = Color(0xFF000000)
val DarkSurface = Color(0xFF0D0D0D)
val DarkBorder = Color(0xFF1E1E1E)
val NeonBlue = Color(0xFFFFFFFF)
val NeonGreen = Color(0xFF00E676)
val SlateGray = Color(0xFF8A8A8A)
val AlertRed = Color(0xFFFF5252)

/**
 * Modern Jetpack Compose VisualTransformation that adds real-time syntax highlighting for
 * common web/js/config languages in our built-in code editor.
 */
class CodeSyntaxHighlighter : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = buildAnnotatedString {
            append(text.text)
            
            // 1. Highlight standard Javascript/Kotlin/CSS/HTML keywords
            val keywords = setOf(
                "const", "let", "var", "function", "return", "if", "else", "class", 
                "import", "from", "export", "default", "true", "false", "null", 
                "async", "await", "try", "catch", "new", "this", "throw", "break",
                "fun", "val", "package", "private", "public", "protected", "override",
                "interface", "object", "string", "number", "boolean", "any"
            )
            val wordPattern = "\\b(${keywords.joinToString("|")})\\b".toRegex()
            for (match in wordPattern.findAll(text.text)) {
                addStyle(
                    style = SpanStyle(color = Color(0xFF00B0FF), fontWeight = FontWeight.Bold), // Saturated Electric Cyan/Blue
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }
            
            // 2. Highlight Strings
            val stringPattern = "\"[^\"]*\"|'[^']*'|`[^`]*`".toRegex()
            for (match in stringPattern.findAll(text.text)) {
                addStyle(
                    style = SpanStyle(color = Color(0xFF00E676)), // Bright Saturated Green
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }
            
            // 3. Highlight Numbers
            val numberPattern = "\\b\\d+\\b".toRegex()
            for (match in numberPattern.findAll(text.text)) {
                addStyle(
                    style = SpanStyle(color = Color(0xFFFF9100)), // Vibrant Orange
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }
            
            // 4. Highlight Brackets and Operators
            val operatorPattern = "[\\[\\]{}()+\\-*/=<>!;|&]".toRegex()
            for (match in operatorPattern.findAll(text.text)) {
                addStyle(
                    style = SpanStyle(color = Color(0xFFFFD54F), fontWeight = FontWeight.Bold), // Neon Yellow/Gold
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }

            // 5. Highlight Comments
            val commentPattern = "//.*|/\\*.*?\\*/".toRegex()
            for (match in commentPattern.findAll(text.text)) {
                addStyle(
                    style = SpanStyle(color = Color(0xFF90A4AE)), // Lighter Saturated Slate Grey
                    start = match.range.first,
                    end = match.range.last + 1
                )
            }
        }
        return TransformedText(highlighted, androidx.compose.ui.text.input.OffsetMapping.Identity)
    }
}

@Composable
fun ProfileDialog(
    profile: SftpProfile?,
    onDismiss: () -> Unit,
    onSave: (SftpProfile) -> Unit
) {
    var label by remember { mutableStateOf(profile?.label ?: "") }
    var host by remember { mutableStateOf(profile?.host ?: "") }
    var port by remember { mutableStateOf(profile?.port?.toString() ?: "22") }
    var username by remember { mutableStateOf(profile?.username ?: "") }
    var authType by remember { mutableStateOf(profile?.authType ?: "PASSWORD") }
    var password by remember { mutableStateOf(profile?.password ?: "") }
    var privateKey by remember { mutableStateOf(profile?.privateKey ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        modifier = Modifier.border(1.dp, DarkBorder, RoundedCornerShape(16.dp)),
        title = {
            Text(
                text = if (profile == null) "Tambah Server SFTP" else "Edit Server SFTP",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Nama Server (Label)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonBlue,
                        focusedLabelColor = NeonBlue,
                        unfocusedBorderColor = DarkBorder,
                        unfocusedLabelColor = SlateGray,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host / IP Address") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonBlue,
                            focusedLabelColor = NeonBlue,
                            unfocusedBorderColor = DarkBorder,
                            unfocusedLabelColor = SlateGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(1.5f)
                    )

                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it },
                        label = { Text("Port") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonBlue,
                            focusedLabelColor = NeonBlue,
                            unfocusedBorderColor = DarkBorder,
                            unfocusedLabelColor = SlateGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.weight(0.7f)
                    )
                }

                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonBlue,
                        focusedLabelColor = NeonBlue,
                        unfocusedBorderColor = DarkBorder,
                        unfocusedLabelColor = SlateGray,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Auth type selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { authType = "PASSWORD" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (authType == "PASSWORD") NeonBlue else PitchBlack,
                            contentColor = if (authType == "PASSWORD") PitchBlack else Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, if (authType == "PASSWORD") Color.Transparent else DarkBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text("Password", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = { authType = "PRIVATE_KEY" },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (authType == "PRIVATE_KEY") NeonBlue else PitchBlack,
                            contentColor = if (authType == "PRIVATE_KEY") PitchBlack else Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, if (authType == "PRIVATE_KEY") Color.Transparent else DarkBorder, RoundedCornerShape(8.dp))
                    ) {
                        Text("Private Key", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (authType == "PASSWORD") {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonBlue,
                            focusedLabelColor = NeonBlue,
                            unfocusedBorderColor = DarkBorder,
                            unfocusedLabelColor = SlateGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    OutlinedTextField(
                        value = privateKey,
                        onValueChange = { privateKey = it },
                        label = { Text("Private Key Content") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonBlue,
                            focusedLabelColor = NeonBlue,
                            unfocusedBorderColor = DarkBorder,
                            unfocusedLabelColor = SlateGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp),
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (label.isNotBlank() && host.isNotBlank() && username.isNotBlank()) {
                        onSave(
                            SftpProfile(
                                id = profile?.id ?: 0,
                                label = label,
                                host = host,
                                port = port.toIntOrNull() ?: 22,
                                username = username,
                                authType = authType,
                                password = if (authType == "PASSWORD") password else null,
                                privateKey = if (authType == "PRIVATE_KEY") privateKey else null
                            )
                        )
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = NeonGreen)
            ) {
                Text("Simpan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = AlertRed)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
fun CreateRemoteItemDialog(
    isFolder: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        modifier = Modifier.border(1.dp, DarkBorder, RoundedCornerShape(16.dp)),
        title = {
            Text(
                text = if (isFolder) "Buat Folder Baru" else "Buat File Baru",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isFolder) "Masukkan nama folder baru:" else "Masukkan nama file baru (contoh: index.js):",
                    color = SlateGray,
                    fontSize = 13.sp
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = { Text(if (isFolder) "Nama folder..." else "Nama file...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonBlue,
                        unfocusedBorderColor = DarkBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onCreate(name) },
                colors = ButtonDefaults.textButtonColors(contentColor = NeonGreen)
            ) {
                Text("Buat", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = AlertRed)
            ) {
                Text("Batal")
            }
        }
    )
}
