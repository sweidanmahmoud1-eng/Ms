package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DeliveryOrder
import com.example.data.util.WhatsAppUtils

/** لون واتساب الرسمي للأزرار. */
val WhatsAppGreen = Color(0xFF25D366)
val WhatsAppGreenDark = Color(0xFF128C7E)

private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

private fun Context.isPackageInstalled(pkg: String): Boolean = try {
    packageManager.getPackageInfo(pkg, 0)
    true
} catch (_: PackageManager.NameNotFoundException) {
    false
}

/**
 * يفتح محادثة واتساب مع الرقم والرسالة الجاهزة.
 * يفضّل تطبيق واتساب (العادي ثم الأعمال)، وإن لم يوجد يفتح wa.me في المتصفح.
 * يعيد false إذا كان الرقم غير صالح أو تعذّر الفتح.
 */
fun openWhatsAppChat(context: Context, phone: String?, message: String): Boolean {
    val url = WhatsAppUtils.buildChatUrl(phone, message)
    if (url == null) {
        Toast.makeText(context, "رقم الهاتف غير صالح لواتساب: ${phone.orEmpty()}", Toast.LENGTH_LONG).show()
        return false
    }
    return launchWhatsAppUrl(context, url)
}

/** يشارك رسالة عبر واتساب دون تحديد رقم (اختيار جهة الاتصال من داخل واتساب). */
fun shareViaWhatsApp(context: Context, message: String): Boolean =
    launchWhatsAppUrl(context, WhatsAppUtils.buildShareUrl(message))

private fun launchWhatsAppUrl(context: Context, url: String): Boolean {
    val uri = Uri.parse(url)
    val installed = WHATSAPP_PACKAGES.firstOrNull { context.isPackageInstalled(it) }
    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        if (installed != null) setPackage(installed)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "واتساب غير مثبت ولا يوجد متصفح لفتح الرابط", Toast.LENGTH_LONG).show()
            false
        }
    }
}

/** زر واتساب أخضر صغير يفتح المحادثة مباشرة برسالة الحالة. */
@Composable
fun WhatsAppButton(
    label: String,
    phone: String?,
    message: String,
    modifier: Modifier = Modifier,
    outlined: Boolean = false
) {
    val context = LocalContext.current
    val enabled = WhatsAppUtils.isValidWhatsAppNumber(phone)
    val content: @Composable () -> Unit = {
        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
    if (outlined) {
        OutlinedButton(
            onClick = { openWhatsAppChat(context, phone, message) },
            enabled = enabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = WhatsAppGreenDark),
            shape = RoundedCornerShape(12.dp),
            modifier = modifier.height(42.dp)
        ) { content() }
    } else {
        Button(
            onClick = { openWhatsAppChat(context, phone, message) },
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
            shape = RoundedCornerShape(12.dp),
            modifier = modifier.height(42.dp)
        ) { content() }
    }
}

/**
 * قسم "تواصل عبر واتساب" لتفاصيل الطلب: اختيار المستلم (عميل/تاجر/سائق)،
 * معاينة الرسالة وتعديلها قبل الإرسال.
 */
@Composable
fun WhatsAppOrderContactSection(
    order: DeliveryOrder,
    modifier: Modifier = Modifier,
    driverPhone: String? = null,
    companyName: String = "MS Delivery"
) {
    var composeFor by remember { mutableStateOf<WhatsAppUtils.Recipient?>(null) }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "تواصل عبر واتساب",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WhatsAppRecipientButton("العميل", order.customerPhone, Modifier.weight(1f).testTag("whatsapp_customer_button")) {
                composeFor = WhatsAppUtils.Recipient.CUSTOMER
            }
            WhatsAppRecipientButton("التاجر", order.merchantPhone, Modifier.weight(1f).testTag("whatsapp_merchant_button")) {
                composeFor = WhatsAppUtils.Recipient.MERCHANT
            }
        }
        if (!WhatsAppUtils.isValidWhatsAppNumber(order.customerPhone)) {
            Text(
                text = "رقم العميل (${order.customerPhone}) غير صالح لواتساب. الصيغة المتوقعة: 07XXXXXXXX",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }

    composeFor?.let { recipient ->
        WhatsAppComposeDialog(
            order = order,
            initialRecipient = recipient,
            driverPhone = driverPhone,
            companyName = companyName,
            onDismiss = { composeFor = null }
        )
    }
}

@Composable
private fun WhatsAppRecipientButton(label: String, phone: String, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = WhatsAppUtils.isValidWhatsAppNumber(phone),
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.height(44.dp)
    ) {
        Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, fontWeight = FontWeight.Bold)
    }
}

/** نافذة لمعاينة رسالة واتساب الجاهزة وتعديلها ثم إرسالها أو مشاركتها. */
@Composable
fun WhatsAppComposeDialog(
    order: DeliveryOrder,
    initialRecipient: WhatsAppUtils.Recipient,
    onDismiss: () -> Unit,
    driverPhone: String? = null,
    companyName: String = "MS Delivery"
) {
    val context = LocalContext.current
    var recipient by remember { mutableStateOf(initialRecipient) }
    var message by remember(recipient) { mutableStateOf(WhatsAppUtils.messageFor(recipient, order, companyName)) }
    val phone = WhatsAppUtils.phoneFor(recipient, order, driverPhone)
    val available = WhatsAppUtils.Recipient.entries.filter {
        it != WhatsAppUtils.Recipient.DRIVER || !driverPhone.isNullOrBlank()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("رسالة واتساب إلى ${recipient.titleAr}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    available.forEach { r ->
                        FilterChip(
                            selected = r == recipient,
                            onClick = { recipient = r },
                            label = { Text(r.titleAr) }
                        )
                    }
                }
                Text(
                    text = "الرقم: ${phone.orEmpty().ifBlank { "غير متوفر" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (WhatsAppUtils.isValidWhatsAppNumber(phone)) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("نص الرسالة") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth().testTag("whatsapp_message_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (openWhatsAppChat(context, phone, message)) onDismiss() },
                enabled = WhatsAppUtils.isValidWhatsAppNumber(phone) && message.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
                modifier = Modifier.testTag("whatsapp_send_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("فتح واتساب")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { if (shareViaWhatsApp(context, message)) onDismiss() }) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("مشاركة")
                }
                TextButton(onClick = onDismiss) { Text("إلغاء") }
            }
        }
    )
}
