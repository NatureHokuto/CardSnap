package jp.meishireader.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ContactsScreen(
    lang: String,
    cards: List<ScannedCard>,
    onEditCard: (ScannedCard) -> Unit,
    onDeleteCard: (ScannedCard) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    val sort = ContactSort.NEWEST_FIRST
    var pendingDelete by remember { mutableStateOf<ScannedCard?>(null) }

    val total = remember(cards) { contactsForTab(cards).size }
    val shown = remember(cards, query, sort) { visibleContacts(cards, query, sort) }
    val byDate = sort == ContactSort.NEWEST_FIRST || sort == ContactSort.OLDEST_FIRST
    val groups: Map<String, List<ScannedCard>> = remember(shown, byDate) {
        if (byDate) shown.groupBy { metMonthKey(it.scannedAt) } else emptyMap()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        CompactSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = uiText(lang, "Search contacts", "\u9023\u7D61\u5148\u3092\u691C\u7D22"),
            clearLabel = uiText(lang, "Clear", "\u30AF\u30EA\u30A2"),
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)
        )

        Text(
            text = uiText(lang, "${shown.size} contacts", "${shown.size}\u4EF6"),
            style = MaterialTheme.typography.labelMedium,
            color = MeishiReaderColors.TextSecondary,
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp)
        )

        if (shown.isEmpty()) {
            Text(
                text = if (total == 0) {
                    uiText(
                        lang,
                        "No contacts yet. Cards you sync appear here.",
                        "\u9023\u7D61\u5148\u306F\u307E\u3060\u3042\u308A\u307E\u305B\u3093\u3002\u540C\u671F\u3057\u305F\u540D\u523A\u304C\u3053\u3053\u306B\u8868\u793A\u3055\u308C\u307E\u3059\u3002"
                    )
                } else {
                    uiText(
                        lang,
                        "No matching contacts.",
                        "\u8A72\u5F53\u3059\u308B\u9023\u7D61\u5148\u304C\u3042\u308A\u307E\u305B\u3093\u3002"
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MeishiReaderColors.TextSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (byDate) {
                    groups.forEach { (monthKey, group) ->
                        item(key = "month-$monthKey") {
                            Text(
                                text = contactMonthHeading(lang, monthKey),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MeishiReaderColors.TextSecondary,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                        items(group, key = { it.id }) { card ->
                            ContactListRow(
                                card = card,
                                lang = lang,
                                onClick = { onEditCard(card) },
                                onDelete = { pendingDelete = card }
                            )
                        }
                    }
                } else {
                    items(shown, key = { it.id }) { card ->
                        ContactListRow(
                            card = card,
                            lang = lang,
                            onClick = { onEditCard(card) },
                            onDelete = { pendingDelete = card }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = {
                Text(
                    uiText(
                        lang,
                        "Delete this contact?",
                        "\u3053\u306E\u9023\u7D61\u5148\u3092\u524A\u9664\u3057\u307E\u3059\u304B\uFF1F"
                    )
                )
            },
            text = {
                Text(
                    uiText(
                        lang,
                        "The card photos are deleted from this app. The contact stays in your phone's Contacts.",
                        "\u540D\u523A\u306E\u5199\u771F\u3092\u3053\u306E\u30A2\u30D7\u30EA\u304B\u3089\u524A\u9664\u3057\u307E\u3059\u3002\u7AEF\u672B\u306E\u9023\u7D61\u5148\u306B\u306F\u6B8B\u308A\u307E\u3059\u3002"
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDeleteCard(target)
                }) {
                    Text(uiText(lang, "Delete", "\u524A\u9664"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(uiText(lang, "Cancel", "\u30AD\u30E3\u30F3\u30BB\u30EB"))
                }
            }
        )
    }
}

@Composable
private fun CompactSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearLabel: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(MaterialTheme.colorScheme.surface, shape)
            .border(1.dp, MaterialTheme.colorScheme.outline, shape)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MeishiReaderColors.TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MeishiReaderColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = clearLabel,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ContactListRow(
    card: ScannedCard,
    lang: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val title = card.fullName.ifBlank {
        card.company.ifBlank { uiText(lang, "No name", "\u540D\u524D\u306A\u3057") }
    }
    val subtitle = listOf(card.company, card.jobTitle)
        .filter { it.isNotBlank() && it != title }
        .joinToString(" \u00B7 ")

    Card(
        shape = CardShape,
        colors = navyTealCardColors(),
        border = navyTealBorder(),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = MeishiSpacing.md, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MeishiReaderColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = metDateIso(card.scannedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MeishiReaderColors.TextSecondary
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = uiText(lang, "Delete", "\u524A\u9664"),
                    tint = MeishiReaderColors.TextSecondary
                )
            }
        }
    }
}

private fun contactMonthHeading(lang: String, monthKey: String): String {
    val ym = YearMonth.parse(monthKey)
    val en = ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
    val ja = ym.format(DateTimeFormatter.ofPattern("yyyy'\u5E74'M'\u6708'", Locale.JAPAN))
    return uiText(lang, en, ja)
}