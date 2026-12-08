package com.dclauncher.ui.home

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dclauncher.data.CalendarEvent
import com.dclauncher.data.CalendarSource
import com.dclauncher.data.Weather
import com.dclauncher.ui.LIcons
import com.dclauncher.ui.LText
import com.dclauncher.ui.glass
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000 + 50)
            now = System.currentTimeMillis()
        }
    }
    return now
}

private fun timeText(ctx: android.content.Context, millis: Long): String {
    val pattern = if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm"
    return DateTimeFormatter.ofPattern(pattern).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}

private fun dateText(millis: Long): String {
    val locale = Locale.getDefault()
    val pattern = if (locale.language == "de") "EEEE, d. MMMM" else "EEEE, MMMM d"
    return DateTimeFormatter.ofPattern(pattern, locale).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}

private fun eventText(ctx: android.content.Context, e: CalendarEvent): String {
    val zone = ZoneId.systemDefault()
    val day = Instant.ofEpochMilli(e.begin).atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    val prefix = when {
        e.begin <= System.currentTimeMillis() && !e.allDay -> "Jetzt"
        day == today -> if (e.allDay) "Heute" else timeText(ctx, e.begin)
        day == today.plusDays(1) -> "Morgen" + if (e.allDay) "" else " " + timeText(ctx, e.begin)
        else -> DateTimeFormatter.ofPattern("EE", Locale.getDefault()).format(day) + if (e.allDay) "" else " " + timeText(ctx, e.begin)
    }
    return "$prefix  ${e.title}"
}

@Composable
private fun WeatherLine(weather: Weather?, showWeather: Boolean, onClick: () -> Unit) {
    if (!showWeather) return
    Row(Modifier.clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
        if (weather != null) {
            Icon(LIcons.forWeather(weather.kind), null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("${weather.tempC}°  ${weather.city}", style = LText.body)
        } else {
            Icon(LIcons.Cloud, null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Wetter einrichten", style = LText.small)
        }
    }
}

/** Uhr oben mittig (Handy / Tablet hochkant). */
@Composable
fun ClockTop(
    weather: Weather?,
    events: List<CalendarEvent>,
    showWeather: Boolean,
    onClock: () -> Unit,
    onEvent: (CalendarEvent?) -> Unit,
    onWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val now = rememberNow()
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.clickable(onClick = onClock), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeText(ctx, now), style = LText.clock)
            Text(dateText(now), style = LText.body.copy(fontSize = 16.sp))
        }
        val event = events.firstOrNull()
        if (showWeather || event != null) {
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                WeatherLine(weather, showWeather, onWeather)
                if (event != null) {
                    Text(
                        eventText(ctx, event), style = LText.body, maxLines = 1, overflow = LText.overflow,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp).clickable { onEvent(event) },
                    )
                }
            }
        }
    }
}

/** Kalender-Karte mit mittiger Uhr (Tablet quer). */
@Composable
fun ClockCard(
    weather: Weather?,
    events: List<CalendarEvent>,
    showWeather: Boolean,
    onClock: () -> Unit,
    onEvent: (CalendarEvent?) -> Unit,
    onWeather: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val now = rememberNow()
    Column(
        modifier
            .glass(RoundedCornerShape(30.dp))
            .padding(horizontal = 24.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.clickable(onClick = onClock), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(timeText(ctx, now), style = LText.clock)
            Text(dateText(now), style = LText.body.copy(fontSize = 16.sp))
        }
        Spacer(Modifier.height(18.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.3f)))
        Spacer(Modifier.height(16.dp))
        WeatherLine(weather, showWeather, onWeather)
        if (events.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            val text = if (CalendarSource.hasPermission(ctx)) "Keine Termine" else "Kalender verbinden"
            Text(text, style = LText.small, modifier = Modifier.clickable { onEvent(null) })
        }
        events.forEach { e ->
            Spacer(Modifier.height(10.dp))
            Text(
                eventText(ctx, e), style = LText.body, maxLines = 1, overflow = LText.overflow,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { onEvent(e) },
            )
        }
    }
}
