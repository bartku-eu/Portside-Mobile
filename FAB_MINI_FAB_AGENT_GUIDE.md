# Wzorzec: rozwijany FAB z MiniFAB-ami (Jetpack Compose / Material 3)

Dokument referencyjny dla agentów implementujących efekt rozwijanego Floating Action Buttona z animowanymi MiniFAB-ami. Wzorzec pochodzi z aplikacji Portside Mobile (`FilesScreen.kt`).

## 1. Efekt

- Główny FAB jest zawsze widoczny w prawym dolnym rogu.
- Kliknięcie głównego FAB:
  - obraca ikonę `+` o 45° (wizualnie `✕`) i rozszerza przycisk do pastylki z etykietą,
  - wysuwa nad nim MiniFAB-y z kaskadowym opóźnieniem,
  - przyciemnia i rozmywa tło (Android 12+),
  - pozwala zamknąć menu przez kliknięcie tła, Wstecz lub ponowny klik FAB.
- MiniFAB-y **wysuwają się z dołu z pełnej wysokości**, nie tylko pojawiają się przez fade/scale.

## 2. Kluczowe parametry

### Główny FAB

| Parametr | Wartość |
|---|---|
| Wysokość | `56.dp` |
| Kształt | `RoundedCornerShape(18.dp)` |
| Cień | `6.dp` |
| Kolor | `primary` / `onPrimary` |
| Padding poziomy zwinięty / rozwinięty | `16.dp` / `20.dp` |
| Rozmiar ikony | `24.dp` |
| Obrót ikony | `0° → 45°`, `200 ms` |
| Animacja szerokości | `animateDpAsState` + `TextMeasurer` (bez `animateContentSize()` — patrz pułapka cienia) |

### MiniFAB

| Parametr | Wartość |
|---|---|
| Kwadrat ikony | `48.dp` |
| Kształt ikony | `RoundedCornerShape(14.dp)` |
| Cień | `4.dp` |
| Kolor ikony | `primaryContainer` / `onPrimaryContainer` |
| Rozmiar ikony | `22.dp` |
| Etykieta | `surface` alpha `0.92`, radius `10.dp`, padding `10.dp × 5.dp` |
| Odstęp etykieta–ikona | `10.dp` |
| Odstęp między MiniFAB-ami | `12.dp` (jako `padding(bottom = 12.dp)` w animowanym elemencie) |

### Scrim i blur

| Parametr | Wartość |
|---|---|
| Krycie scrimu | `0.28f` |
| Blur | `10.dp` tylko dla `Build.VERSION.SDK_INT >= Build.VERSION_CODES.S` |
| Kolor scrimu | `MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f)` |
| Kliknięcie scrimu | zamyka menu, `indication = null` |

### Animacje MiniFAB

| Parametr | Wartość |
|---|---|
| Wejście — slide | `slideInVertically`, `320 ms`, `FastOutSlowInEasing` |
| Offset początkowy | `{ fullHeight -> fullHeight + 16 }` (pełna wysokość + 16 px) |
| Wejście — fade | `fadeIn`, `160 ms` |
| Wyjście — slide | `slideOutVertically`, `180 ms`, `FastOutSlowInEasing` |
| Offset końcowy | `{ fullHeight -> fullHeight + 8 }` |
| Wyjście — fade | `fadeOut`, `120 ms` |
| Kolejność / opóźnienia | dolny `0 ms`, środkowy `60 ms`, górny `120 ms` |

## 3. Najważniejsza pułapka

**NIE owijaj listy MiniFAB-ów w zewnętrzny `AnimatedVisibility`.**

Jeśli zrobisz:

```kotlin
AnimatedVisibility(visible = expanded) {
    Column {
        StaggeredMiniFab(visible = expanded) // BŁĄD: pierwsza kompozycja ma visible=true
    }
}
```

dzieci zostaną skomponowane dopiero po rozwinięciu, od razu z `visible = true`, więc ich animacja `slideInVertically` nigdy nie startuje — elementy po prostu się pojawiają.

Poprawnie:

- brak zewnętrznego `AnimatedVisibility`,
- każdy MiniFAB jest zawsze w kompozycji i ma własne `AnimatedVisibility(visible = expanded)`,
- odstępy `12.dp` są **wewnątrz** animowanego elementu (`Row(modifier = Modifier.padding(bottom = 12.dp))`), a nie przez `Arrangement.spacedBy` na zewnętrznej kolumnie — inaczej po zwinięciu zostaje pusta przestrzeń.

Dodatkowa pułapka: **`Modifier.animateContentSize()` na `Surface` z `shadowElevation`** potrafi wyrenderować kanciasty/prostokątny cień pod przyciskiem (szczególnie widoczny w jasnym motywie). Zamiast tego animuj szerokość jawnie przez `animateDpAsState` i mierz tekst przez `TextMeasurer` — cień jest wtedy rysowany poprawnie po zaokrąglonym kształcie.

Kolejna pułapka: przy animowaniu szerokości `Row` nie może używać `Arrangement.Center` ani `AnimatedVisibility` z domyślnym rozszerzaniem etykiety. Gdy przycisk jest jeszcze wąski, etykieta rozszerza się szybciej niż `Surface`, zawartość nadmiarowo wychodzi poza przycisk i jest przycinana po prawej. Ikona ma być zakotwiczona po lewej (`Arrangement.Start`, stały padding `16.dp`), a etykieta ma być umieszczona w slocie o animowanej szerokości `0 → labelWidth + 8.dp` z `clipToBounds()`. Wtedy w każdej klatce tekst jest przycinany tylko do własnego rosnącego slotu i nic nie „ucieka”.

## 4. Gotowy kod do przeniesienia

```kotlin
package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class FabMiniAction(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

@Composable
fun ExpandableFabMenu(
    expanded: Boolean,
    onToggle: () -> Unit,
    actions: List<FabMiniAction>,
    menuLabel: String,
    expandDescription: String,
    collapseDescription: String,
    modifier: Modifier = Modifier,
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 45f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "fabIconRotation",
    )
    val labelStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelWidth = with(density) {
        textMeasurer.measure(text = menuLabel, style = labelStyle).size.width.toDp()
    }
    val labelSlot by animateDpAsState(
        targetValue = if (expanded) labelWidth + 8.dp else 0.dp,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "fabLabelSlot",
    )
    val fabWidth = 56.dp + labelSlot
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
    ) {
        actions.forEachIndexed { index, action ->
            StaggeredMiniFab(
                visible = expanded,
                delayMillis = (actions.lastIndex - index) * 60,
                label = action.label,
                icon = action.icon,
                enabled = action.enabled,
                onClick = action.onClick,
            )
        }
        Surface(
            onClick = onToggle,
            modifier = Modifier
                .width(fabWidth)
                .height(56.dp)
                .semantics { role = Role.Button },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = if (expanded) collapseDescription else expandDescription,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer { rotationZ = rotation },
                )
                Box(
                    modifier = Modifier
                        .width(labelSlot)
                        .clipToBounds(),
                ) {
                    Text(
                        text = menuLabel,
                        style = labelStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StaggeredMiniFab(
    visible: Boolean,
    delayMillis: Int,
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            animationSpec = tween(
                durationMillis = 320,
                delayMillis = delayMillis,
                easing = FastOutSlowInEasing,
            ),
            initialOffsetY = { fullHeight -> fullHeight + 16 },
        ) + fadeIn(tween(durationMillis = 160, delayMillis = delayMillis)),
        exit = slideOutVertically(
            animationSpec = tween(
                durationMillis = 180,
                easing = FastOutSlowInEasing,
            ),
            targetOffsetY = { fullHeight -> fullHeight + 8 },
        ) + fadeOut(tween(durationMillis = 120)),
    ) {
        Row(
            modifier = Modifier.padding(bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
            ) {
                Text(
                    text = label,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Surface(
                onClick = onClick,
                enabled = enabled,
                modifier = Modifier
                    .size(48.dp)
                    .semantics { role = Role.Button },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shadowElevation = 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
```

## 5. Osadzenie w ekranie

```kotlin
@Composable
fun MyScreen(content: @Composable () -> Unit) {
    var fabExpanded by remember { mutableStateOf(false) }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val scrimInteraction = remember { MutableInteractionSource() }

    BackHandler(enabled = fabExpanded) {
        fabExpanded = false
    }

    Box(Modifier.fillMaxSize()) {
        // Treść ekranu — rozmywana, gdy menu jest otwarte
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (fabExpanded && canBlur) Modifier.blur(10.dp) else Modifier),
        ) {
            content()
        }

        // Scrim przechwytujący kliknięcia
        if (fabExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                    ) { fabExpanded = false },
            )
        }

        // FAB i MiniFAB-y — zawsze nad scrimem, pozostają ostre
        ExpandableFabMenu(
            expanded = fabExpanded,
            onToggle = { fabExpanded = !fabExpanded },
            menuLabel = "Dodaj",
            expandDescription = "Dodaj",
            collapseDescription = "Zamknij menu",
            actions = listOf(
                FabMiniAction(
                    label = "Akcja 1",
                    icon = Icons.Rounded.Edit,
                    onClick = { fabExpanded = false; /* ... */ },
                ),
                FabMiniAction(
                    label = "Akcja 2",
                    icon = Icons.Rounded.Delete,
                    onClick = { fabExpanded = false; /* ... */ },
                ),
            ),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(16.dp),
        )
    }
}
```

Dodatkowo w prawdziwym ekranie:
- resetuj `fabExpanded = false` przy zmianie podstrony/klucza (`LaunchedEffect(key) { fabExpanded = false }`);
- ukrywaj menu, gdy ekran jest w stanie ładowania;
- przekazuj `enabled = !busy` do akcji;
- `blur` jest dostępny od Androida 12 (API 31); na starszych systemach zostaje sam scrim.

## 6. Checklist dla agenta

- [ ] Czy MiniFAB-y są zawsze w kompozycji i mają własne `AnimatedVisibility`?
- [ ] Czy nie ma zewnętrznego `AnimatedVisibility` wokół listy MiniFAB-ów?
- [ ] Czy `padding(bottom = 12.dp)` jest wewnątrz animowanego elementu?
- [ ] Czy opóźnienia są kaskadowe: dolny `0 ms`, kolejne `+60 ms`?
- [ ] Czy główny FAB obraca ikonę o `45°` w `200 ms`?
- [ ] Czy szerokość głównego FAB jest animowana przez `animateDpAsState`, a nie `animateContentSize()` (unikamy kanciastego cienia)?
- [ ] Czy ikona jest zakotwiczona po lewej (`Arrangement.Start`), a etykieta rośnie w `clipToBounds()` zamiast `Arrangement.Center` + domyślnego `AnimatedVisibility` (unikamy zanikania prawej części)?
- [ ] Czy scrim ma `alpha ≈ 0.28` i zamyka menu po kliknięciu?
- [ ] Czy blur jest tylko na API 31+?
- [ ] Czy `BackHandler` zamyka menu zamiast nawigować wstecz?
- [ ] Czy menu zamyka się po wybraniu akcji i przy zmianie podstrony?
- [ ] Czy przyciski mają `contentDescription` i `Role.Button`?
- [ ] Czy dodano test interakcji (rozwijanie/zwijanie/wybór akcji) i zrzut rozwiniętego stanu?
