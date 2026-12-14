package com.stockify.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.stockify.app.ui.theme.StockifyColors

/** Field dengan label di atasnya. [error] menggantikan [hint] dan membuat garisnya merah. */
@Composable
fun StockifyTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    prefix: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val message = error ?: hint
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.bodyLarge,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics {
                // Hanya saat kosong: kalau selalu ada, pembaca layar tidak membacakan isinya.
                if (value.isEmpty()) contentDescription = label
            },
            enabled = enabled,
            isError = error != null,
            singleLine = singleLine,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium) },
            prefix = prefix,
            trailingIcon = trailingIcon,
            supportingText = message?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            shape = if (singleLine) CircleShape else RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                disabledContainerColor = MaterialTheme.colorScheme.surface,
                errorContainerColor = MaterialTheme.colorScheme.surface,
                focusedPlaceholderColor = StockifyColors.Placeholder,
                unfocusedPlaceholderColor = StockifyColors.Placeholder,
            ),
        )
    }
}

/** Field nominal rupiah. [value] hanya berisi angka; titik ribuan hanya tampilan. */
@Composable
fun MoneyField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    enabled: Boolean = true,
) {
    StockifyTextField(
        label = label,
        value = value,
        onValueChange = { onValueChange(digitsOnly(it)) },
        modifier = modifier,
        placeholder = "0",
        hint = hint,
        error = error,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = ThousandsTransformation,
        prefix = { Text("Rp", Modifier.padding(end = 4.dp)) },
    )
}

/** Field jumlah barang, maksimal 4 digit. */
@Composable
fun QuantityField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    hint: String? = null,
) = StockifyTextField(
    label,
    value,
    { onValueChange(digitsOnly(it).take(4)) },
    modifier,
    placeholder = "0",
    hint = hint,
    error = error,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
)

/** Maksimal 10 digit, cukup untuk batas total struk Rp1.000.000.000. */
internal fun digitsOnly(input: String) =
    input.filter { it in '0'..'9' }.trimStart('0').take(10)
        .ifEmpty { if ('0' in input) "0" else "" }

internal object ThousandsTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.length
        val grouped = text.text.reversed().chunked(3).joinToString(".").reversed()
        return TransformedText(
            AnnotatedString(grouped),
            object : OffsetMapping {
                // Titik di kanan kursor = banyaknya kelompok tiga digit yang utuh di kanannya.
                override fun originalToTransformed(offset: Int): Int {
                    val right = digits - offset
                    val dotsRight = minOf(right / 3, (digits - 1) / 3)
                    return grouped.length - right - dotsRight
                }

                override fun transformedToOriginal(offset: Int) =
                    grouped.take(offset).count { it != '.' }
            },
        )
    }
}

@Composable
fun PasswordField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Minimal 8 karakter",
    error: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
) = StockifyTextField(
    label = label,
    value = value,
    onValueChange = onValueChange,
    modifier = modifier,
    placeholder = placeholder,
    error = error,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
    keyboardActions = KeyboardActions(onDone = { onDone() }),
)
