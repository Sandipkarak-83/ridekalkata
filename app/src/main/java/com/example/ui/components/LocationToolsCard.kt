package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.stores.PickupSearchIndex
import com.example.model.KolkataData
import com.example.model.KolkataSpot
import com.example.model.ParcelWeightTier
import com.example.model.SHOP_PICKUP_PRIORITY_SURCHARGE_INR
import com.example.ui.theme.CabAmber
import com.example.ui.theme.HooghlyTeal
import com.example.ui.theme.ParcelCoral

@Composable
fun LocationSearchAndPasteCard(
    favorites: List<KolkataSpot>,
    pickupName: String,
    dropName: String,
    onSetPickup: (KolkataSpot) -> Unit,
    onSetDrop: (KolkataSpot) -> Unit,
    onToggleFavorite: (KolkataSpot) -> Unit,
    onCustomPinned: (KolkataSpot, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    searchIndex: PickupSearchIndex? = null
) {
    val clipboard = LocalClipboardManager.current
    var query by remember { mutableStateOf("") }
    var urlInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val availableSpots = remember(favorites, urlInput) {
        val merged = linkedMapOf<String, KolkataSpot>()
        KolkataData.allSpots().forEach { merged[it.name.lowercase()] = it }
        favorites.forEach { merged[it.name.lowercase()] = it }
        merged.values.toList()
    }

    LaunchedEffect(availableSpots, searchIndex) {
        searchIndex?.rebuild(availableSpots)
    }

    val searchResults = remember(query, availableSpots, searchIndex) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else if (searchIndex != null) searchIndex.search(q, limit = 5)
        else availableSpots.filter {
            it.name.lowercase().contains(q) || it.zone.lowercase().contains(q)
        }.take(5)
    }

    fun pinFromUrl(asPickup: Boolean) {
        val coords = KolkataData.parseCoordinatesFromInput(urlInput)
        if (coords == null) {
            isError = true
            feedback = "Paste a valid Google Maps link or lat,lng (e.g. 22.5535, 88.3506)."
        } else {
            val spot = KolkataData.createCustomSpotFromLatLng(coords.first, coords.second)
            onCustomPinned(spot, asPickup)
            isError = false
            feedback = "Pinned ${spot.name} as ${if (asPickup) "Pickup" else "Drop"} on 3D map."
            urlInput = ""
        }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Instant Search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; feedback = null },
                label = { Text("Search Kolkata places") },
                placeholder = { Text("e.g. Park Street, Airport, Howrah…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = HooghlyTeal) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("location_search_input")
            )

            // Search results with instant Pickup, Drop, and Star actions
            if (searchResults.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    searchResults.forEach { spot ->
                        val isFav = favorites.any { it.name.equals(spot.name, ignoreCase = true) }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spot.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = spot.zone,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SmallActionChip(
                                    label = "Pickup",
                                    color = HooghlyTeal,
                                    onClick = {
                                        onSetPickup(spot)
                                        query = ""
                                    },
                                    tag = "search_set_pickup_${spot.name.lowercase().replace(" ", "_")}"
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                SmallActionChip(
                                    label = "Drop",
                                    color = CabAmber,
                                    onClick = {
                                        onSetDrop(spot)
                                        query = ""
                                    },
                                    tag = "search_set_drop_${spot.name.lowercase().replace(" ", "_")}"
                                )
                                IconButton(
                                    onClick = { onToggleFavorite(spot) },
                                    modifier = Modifier.testTag("search_star_${spot.name.lowercase().replace(" ", "_")}")
                                ) {
                                    Icon(
                                        imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = if (isFav) "Remove favorite" else "Add to favorites",
                                        tint = if (isFav) CabAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Copy Google Maps URL chips for active Pickup & Drop
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val spot = KolkataData.spotByName(pickupName)
                        clipboard.setText(AnnotatedString(KolkataData.googleMapsUrl(spot)))
                        isError = false
                        feedback = "Copied Google Maps link for ${spot.name}."
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("copy_pickup_url_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = HooghlyTeal)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy Pickup URL", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val spot = KolkataData.spotByName(dropName)
                        clipboard.setText(AnnotatedString(KolkataData.googleMapsUrl(spot)))
                        isError = false
                        feedback = "Copied Google Maps link for ${spot.name}."
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("copy_drop_url_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp), tint = CabAmber)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy Drop URL", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Paste Google Maps URL or lat,lng coordinates bar
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it; feedback = null },
                label = { Text("Paste Maps URL or lat,lng") },
                placeholder = { Text("22.5535, 88.3506 or maps.google.com/?q=…") },
                leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, tint = CabAmber) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text.orEmpty().trim()
                            if (pasted.isNotEmpty()) {
                                urlInput = pasted
                                feedback = null
                            } else {
                                isError = true
                                feedback = "Clipboard is empty."
                            }
                        },
                        modifier = Modifier.testTag("paste_clipboard_url_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste from clipboard", tint = CabAmber)
                    }
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("paste_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { pinFromUrl(asPickup = true) },
                    enabled = urlInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = HooghlyTeal, contentColor = Color(0xFF002119)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pin_url_pickup_button")
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pin Pickup", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { pinFromUrl(asPickup = false) },
                    enabled = urlInput.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = CabAmber, contentColor = Color(0xFF1A1400)),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pin_url_drop_button")
                ) {
                    Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pin Drop", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            if (feedback != null) {
                Text(
                    text = feedback.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isError) MaterialTheme.colorScheme.error else HooghlyTeal,
                    modifier = Modifier.testTag("location_tools_feedback")
                )
            }

            // Favorites Section with live count & 1-tap Pickup/Drop chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = CabAmber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Favorites (${favorites.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("favorites_count_label")
                    )
                }
                val currentPickupSpot = KolkataData.spotByName(pickupName)
                val pickupStarred = favorites.any { it.name.equals(currentPickupSpot.name, ignoreCase = true) }
                Text(
                    text = if (pickupStarred) "★ Pickup Saved" else "☆ Star Pickup",
                    style = MaterialTheme.typography.labelSmall,
                    color = CabAmber,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onToggleFavorite(currentPickupSpot) }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .testTag("star_current_pickup_chip")
                )
            }

            if (favorites.isEmpty()) {
                Text(
                    text = "Tap the star on any search result or custom pin to save quick 1-tap places.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(favorites, key = { it.name }) { fav ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, CabAmber.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = fav.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                SmallActionChip(
                                    label = "P",
                                    color = HooghlyTeal,
                                    onClick = { onSetPickup(fav) },
                                    tag = "fav_pickup_${fav.name.lowercase().replace(" ", "_")}"
                                )
                                SmallActionChip(
                                    label = "D",
                                    color = CabAmber,
                                    onClick = { onSetDrop(fav) },
                                    tag = "fav_drop_${fav.name.lowercase().replace(" ", "_")}"
                                )
                                IconButton(
                                    onClick = { onToggleFavorite(fav) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove ${fav.name} from favorites",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ParcelOptionsCard(
    selectedWeight: ParcelWeightTier,
    shopPickupPriority: Boolean,
    parcelNote: String,
    onWeightSelected: (ParcelWeightTier) -> Unit,
    onShopPriorityChange: (Boolean) -> Unit,
    onParcelNoteChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, ParcelCoral.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storefront, contentDescription = null, tint = ParcelCoral, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Parcel Details (Up to 20 kg)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = "Select Weight Tier",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ParcelWeightTier.entries) { tier ->
                    val selected = tier == selectedWeight
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) ParcelCoral.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) ParcelCoral else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onWeightSelected(tier) }
                            .testTag("parcel_weight_${tier.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = tier.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) ParcelCoral else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (tier.surchargeInr == 0) "Base fare" else "+₹${tier.surchargeInr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Shop / Store Pickup Priority toggle
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (shopPickupPriority) ParcelCoral.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    1.dp,
                    if (shopPickupPriority) ParcelCoral.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Shop / Store Pickup Priority (+₹$SHOP_PICKUP_PRIORITY_SURCHARGE_INR)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Fast doorstep dispatch & box handling for local shops.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = shopPickupPriority,
                        onCheckedChange = onShopPriorityChange,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = ParcelCoral),
                        modifier = Modifier.testTag("shop_pickup_priority_switch")
                    )
                }
            }

            OutlinedTextField(
                value = parcelNote,
                onValueChange = onParcelNoteChange,
                label = { Text("Parcel item & shop/receiver note") },
                placeholder = { Text("e.g., Grocery carton, shop bill #14, call on arrival") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parcel_note_input"),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun SmallActionChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}
