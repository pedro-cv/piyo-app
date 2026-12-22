package bo.piyo.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import bo.piyo.app.R
import bo.piyo.app.domain.LineColors
import bo.piyo.app.domain.geo.Geo
import bo.piyo.app.domain.model.Itinerary
import bo.piyo.app.domain.model.LatLng
import bo.piyo.app.domain.model.Leg
import bo.piyo.app.domain.model.Line
import bo.piyo.app.domain.model.TripRecord
import bo.piyo.app.domain.model.Variant
import bo.piyo.app.domain.routing.TripGuide
import bo.piyo.app.map.MapCamera
import bo.piyo.app.map.MapContent
import bo.piyo.app.map.MapLine
import bo.piyo.app.map.MapPoint
import bo.piyo.app.ui.LocalContainer
import bo.piyo.app.ui.LocalSession
import bo.piyo.app.ui.components.IconCircleButton
import bo.piyo.app.ui.components.LineChip
import bo.piyo.app.ui.components.SegmentStrip
import bo.piyo.app.ui.theme.LocalPiyo
import bo.piyo.app.ui.util.animatedPosition
import bo.piyo.app.ui.util.arrivalTime
import bo.piyo.app.ui.util.rememberCenterOnMe
import bo.piyo.app.ui.util.rememberLocationPermission
import kotlinx.coroutines.launch

private val SHEET_PEEK = 158.dp
private val ACTION_BAR = 72.dp

private const val ROUTE_ZOOM = 13.5
private const val CENTER_ZOOM = 15.5
private const val FOLLOW_ZOOM = 16.0

/** 03 Detalle de ruta */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailScreen(itineraryId: String, onBack: () -> Unit, onHome: () -> Unit) {
    val t = LocalPiyo.current
    val c = LocalContainer.current
    val session = LocalSession.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val itinerary = session.find(itineraryId)
    if (itinerary == null) {
        onBack()
        return
    }

    val position by c.location.position.collectAsStateWithLifecycle()
    val scaffoldState = rememberBottomSheetScaffoldState()
    val active = session.activeTrip?.id == itinerary.id
    val destinationLabel = session.request?.destinationLabel?.takeIf { it.isNotBlank() }
        ?: (itinerary.legs.last() as? Leg.Walk)?.toLabel
        ?: ""

    val routePoints = remember(itinerary) {
        itinerary.legs.flatMap { leg -> if (leg is Leg.Ride) leg.path else listOf(leg.from, leg.to) }
    }
    var camera by remember(itinerary) {
        mutableStateOf(MapCamera(centerOf(itinerary), ROUTE_ZOOM, fit = routePoints))
    }
    var starred by remember { mutableStateOf(false) }
    var follow by remember { mutableStateOf(true) }
    var maxLeg by remember(itinerary) { mutableIntStateOf(0) }
    var arrivalShown by remember(itinerary) { mutableStateOf(false) }
    var permissionDenied by remember { mutableStateOf(false) }

    val guidance = remember(active, position, maxLeg) {
        position?.takeIf { active }?.let { TripGuide.guide(itinerary, it, maxLeg) }
    }

    LaunchedEffect(guidance?.legIndex) {
        guidance?.let { maxLeg = maxOf(maxLeg, it.legIndex) }
    }
    LaunchedEffect(active, position, follow) {
        if (active && follow) {
            position?.let { camera = MapCamera(it, FOLLOW_ZOOM, animate = true) }
        }
    }
    DisposableEffect(Unit) {
        c.location.startTracking()
        onDispose { if (session.activeTrip == null) c.location.stopTracking() }
    }

    val centerOnMe = rememberCenterOnMe { point ->
        if (!c.location.tracking.value) c.location.startTracking()
        follow = true
        camera = MapCamera(point, CENTER_ZOOM, seq = camera.seq + 1, animate = true)
    }

    fun followMe() {
        follow = true
        position?.let { camera = MapCamera(it, FOLLOW_ZOOM, seq = camera.seq + 1, animate = true) }
    }

    fun fitRoute() {
        follow = false
        camera = MapCamera(
            centerOf(itinerary),
            ROUTE_ZOOM,
            fit = routePoints,
            seq = camera.seq + 1,
            animate = true,
        )
    }

    fun startTrip() {
        session.activeTrip = itinerary
        session.tripStartedAt = System.currentTimeMillis()
        maxLeg = 0
        arrivalShown = false
        follow = true
        c.location.startTracking()
    }

    val askLocation = rememberLocationPermission(onDenied = { permissionDenied = true }) { startTrip() }

    fun finishTrip(arrived: Boolean) {
        val now = System.currentTimeMillis()
        val record = itinerary.toTripRecord(
            startedAt = session.tripStartedAt.takeIf { it > 0 } ?: now,
            finishedAt = now,
            originLabel = session.request?.originLabel ?: "",
            destinationLabel = destinationLabel,
            arrived = arrived,
        )
        c.location.stopTracking()
        session.activeTrip = null
        scope.launch {
            c.trips.add(record)
            c.settings.recordCompletedTrip()
            session.showNps = c.settings.shouldAskNps()
            if (!session.showNps) onHome()
        }
    }

    fun share() {
        val text = context.getString(
            R.string.share_text,
            session.request?.originLabel ?: context.getString(R.string.my_location),
            destinationLabel,
            itinerary.totalMinutes,
            itinerary.lines.joinToString(" + ") { it.display }.ifBlank { context.getString(R.string.walking_only) },
            itinerary.fareBs,
        )
        val intent = Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
        context.startActivity(Intent.createChooser(intent, null))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(t.bg),
    ) {
        BottomSheetScaffold(
            modifier = Modifier.fillMaxSize(),
            scaffoldState = scaffoldState,
            sheetPeekHeight = SHEET_PEEK + ACTION_BAR,
            sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            sheetContainerColor = t.surface,
            sheetContentColor = t.ink,
            containerColor = Color.Transparent,
            sheetContent = {
                TripSheet(
                    itinerary = itinerary,
                    guidance = guidance,
                    destinationLabel = destinationLabel,
                    starred = starred,
                    onToggleStar = { starred = !starred },
                )
            },
        ) {
            // Scaffold padding is ignored on purpose: the map also shows under the sheet.
            Box(Modifier.fillMaxSize()) {
                RouteMap(itinerary, camera, position)
                TopControls(
                    active = active,
                    elapsedMinutes = elapsedMinutes(session.tripStartedAt),
                    onBack = onBack,
                    onStart = { askLocation(true) },
                    onFollow = ::followMe,
                    onCenterOnMe = centerOnMe,
                    onFitRoute = ::fitRoute,
                )
            }
        }
        TripActionBar(
            active = active,
            onStart = { askLocation(true) },
            onFinish = { finishTrip(arrived = guidance?.arrived == true) },
            onShowSteps = { scope.launch { scaffoldState.bottomSheetState.expand() } },
            onShare = ::share,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    if (guidance?.arrived == true && !arrivalShown) {
        ArrivedDialog(
            destinationLabel = destinationLabel,
            onFinish = {
                arrivalShown = true
                finishTrip(arrived = true)
            },
            onKeepGoing = { arrivalShown = true },
        )
    }
    if (permissionDenied) {
        LocationNeededDialog(onClose = { permissionDenied = false })
    }
    if (session.showNps) {
        NpsSheet(
            itinerary,
            onClose = {
                session.showNps = false
                onHome()
            },
        )
    }
}

/** Own composable so the per-frame dot animation recomposes only the map, not the whole screen. */
@Composable
private fun RouteMap(itinerary: Itinerary, camera: MapCamera, position: LatLng?) {
    val t = LocalPiyo.current
    val c = LocalContainer.current
    val accuracy by c.location.accuracyM.collectAsStateWithLifecycle()
    val shown = animatedPosition(position)
    val content = remember(itinerary, camera, t.dark, shown, accuracy) {
        mapContentFor(itinerary, camera, t.dark, shown, accuracy) { line, variant -> LineColors.colorOf(line, variant) }
    }
    c.mapProvider.Map(Modifier.fillMaxSize(), content, onTap = null, onCameraIdle = null, drag = null)
}

@Composable
private fun TopControls(
    active: Boolean,
    elapsedMinutes: Int,
    onBack: () -> Unit,
    onStart: () -> Unit,
    onFollow: () -> Unit,
    onCenterOnMe: () -> Unit,
    onFitRoute: () -> Unit,
) {
    Row(
        Modifier
            .statusBarsPadding()
            .padding(14.dp)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconCircleButton(
                Icons.AutoMirrored.Rounded.ArrowBack,
                stringResource(R.string.back),
                onClick = onBack,
                filled = true,
            )
            if (active) {
                FilledTonalButton(onClick = onFollow) {
                    IconLabel(Icons.Rounded.Navigation, stringResource(R.string.trip_in_progress, elapsedMinutes))
                }
            } else {
                StartButton(onStart)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconCircleButton(
                Icons.Rounded.MyLocation,
                stringResource(R.string.center_on_me),
                onClick = onCenterOnMe,
                filled = true,
            )
            IconCircleButton(
                Icons.Rounded.CenterFocusStrong,
                stringResource(R.string.fit_route),
                onClick = onFitRoute,
                filled = true,
            )
        }
    }
}

@Composable
private fun TripActionBar(
    active: Boolean,
    onStart: () -> Unit,
    onFinish: () -> Unit,
    onShowSteps: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalPiyo.current
    Row(
        modifier
            .fillMaxWidth()
            .background(t.surface)
            .navigationBarsPadding()
            .height(ACTION_BAR)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (active) {
            Button(
                onClick = onFinish,
                colors = ButtonDefaults.buttonColors(containerColor = t.danger, contentColor = Color.White),
            ) {
                IconLabel(Icons.Rounded.CheckCircle, stringResource(R.string.end_trip))
            }
        } else {
            StartButton(onStart)
        }
        FilledTonalButton(onClick = onShowSteps) {
            IconLabel(Icons.AutoMirrored.Rounded.List, stringResource(R.string.action_steps))
        }
        FilledTonalButton(onClick = onShare) {
            IconLabel(Icons.Rounded.Share, stringResource(R.string.action_share))
        }
    }
}

@Composable
private fun StartButton(onClick: () -> Unit) {
    val t = LocalPiyo.current
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = t.primary, contentColor = t.onPrimary),
    ) {
        IconLabel(
            Icons.Rounded.NearMe,
            stringResource(R.string.start_trip),
            iconSize = 20.dp,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Button content: icon followed by its label. */
@Composable
private fun IconLabel(icon: ImageVector, text: String, iconSize: Dp = 18.dp, fontWeight: FontWeight? = null) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize))
    Spacer(Modifier.width(6.dp))
    Text(text, fontWeight = fontWeight)
}

@Composable
private fun TripSheet(
    itinerary: Itinerary,
    guidance: TripGuide.Guidance?,
    destinationLabel: String,
    starred: Boolean,
    onToggleStar: () -> Unit,
) {
    val t = LocalPiyo.current
    Column(
        Modifier
            .fillMaxHeight(0.64f)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(bottom = ACTION_BAR + 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (guidance != null) {
            GuidanceHeader(itinerary, guidance, destinationLabel)
        } else {
            ArrivalHeader(itinerary.totalMinutes, starred, onToggleStar)
        }
        Box(
            Modifier
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, t.line, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            SegmentStrip(itinerary)
        }
        HorizontalDivider(color = t.line)
        itinerary.legs.forEachIndexed { i, leg ->
            Step(
                leg,
                last = i == itinerary.legs.lastIndex,
                current = guidance?.legIndex == i,
                walkOnly = itinerary.rides.isEmpty(),
            )
        }
    }
}

@Composable
private fun ArrivalHeader(totalMinutes: Int, starred: Boolean, onToggleStar: () -> Unit) {
    val t = LocalPiyo.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(totalMinutes.toString(), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = t.ink)
        Text(" min", fontSize = 15.sp, color = t.ink)
        Text("  |  ", fontSize = 15.sp, color = t.muted)
        Text(
            stringResource(R.string.arrival_time, arrivalTime(totalMinutes)),
            fontSize = 15.sp,
            color = t.ink,
            modifier = Modifier.weight(1f),
        )
        IconCircleButton(
            if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            stringResource(R.string.save_route),
            onClick = onToggleStar,
            filled = true,
            tint = if (starred) t.accent else t.primary,
        )
    }
}

/** What to do now, from [TripGuide]: one line in bold, one detail line. */
@Composable
private fun GuidanceHeader(itinerary: Itinerary, guidance: TripGuide.Guidance, destinationLabel: String) {
    val t = LocalPiyo.current
    val leg = itinerary.legs[guidance.legIndex]
    val (title, detail) = guidanceText(itinerary, guidance, destinationLabel)
    val subtitle = if (guidance.offRoute) {
        stringResource(R.string.guide_off_route, Geo.formatDistance(guidance.offRouteM.toDouble()))
    } else {
        detail
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (leg is Leg.Ride) {
            LineChip(leg.line, color = LineColors.colorOf(leg.line, leg.variant))
        } else {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(t.primarySoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Navigation, null, tint = t.primary, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = t.ink, maxLines = 2)
            if (subtitle.isNotBlank()) {
                Text(subtitle, fontSize = 13.sp, color = if (guidance.offRoute) t.danger else t.muted)
            }
        }
    }
}

/** Title and detail for the current phase; the detail may be empty. */
@Composable
private fun guidanceText(
    itinerary: Itinerary,
    guidance: TripGuide.Guidance,
    destinationLabel: String,
): Pair<String, String> {
    val leg = itinerary.legs[guidance.legIndex]
    val distance = Geo.formatDistance(guidance.remainingM.toDouble())
    return when (guidance.phase) {
        TripGuide.Phase.WALK_TO_BOARD -> {
            val nextRide = itinerary.legs.drop(guidance.legIndex).filterIsInstance<Leg.Ride>().firstOrNull()
            val title = stringResource(R.string.guide_walk_to, distance, (leg as Leg.Walk).toLabel)
            title to (nextRide?.let { stringResource(R.string.guide_then_board, it.line.display) } ?: "")
        }

        TripGuide.Phase.RIDE -> {
            val ride = leg as Leg.Ride
            stringResource(R.string.guide_ride, ride.line.display, ride.alightLabel) to
                stringResource(R.string.guide_remaining, distance)
        }

        TripGuide.Phase.PREPARE_ALIGHT ->
            stringResource(R.string.guide_prepare, (leg as Leg.Ride).alightLabel) to
                stringResource(R.string.guide_remaining, distance)

        TripGuide.Phase.WALK_TO_DESTINATION ->
            stringResource(R.string.guide_walk_to, distance, destinationLabel) to ""

        TripGuide.Phase.ARRIVED ->
            stringResource(R.string.arrived_title, destinationLabel) to stringResource(R.string.arrived_body)
    }
}

@Composable
private fun Step(leg: Leg, last: Boolean, current: Boolean, walkOnly: Boolean) {
    val t = LocalPiyo.current
    val highlight = if (current) {
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(t.primarySoft)
            .padding(8.dp)
    } else {
        Modifier
    }
    Row(highlight, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StepMarker(leg, last)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            when (leg) {
                is Leg.Walk -> WalkStepText(leg, last, walkOnly)
                is Leg.Ride -> RideStepText(leg)
            }
        }
    }
}

/** Timeline mark: a ring for walks, a bar in the line color for rides. */
@Composable
private fun StepMarker(leg: Leg, last: Boolean) {
    val t = LocalPiyo.current
    Box(
        Modifier
            .width(24.dp)
            .height(if (leg is Leg.Ride) 56.dp else 40.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        when (leg) {
            is Leg.Walk -> Box(
                Modifier
                    .padding(top = 4.dp)
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(t.surface)
                    .border(3.dp, if (last) t.accent else t.ink, CircleShape),
            )

            is Leg.Ride -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .width(6.dp)
                    .clip(CircleShape)
                    .background(LineColors.colorOf(leg.line, leg.variant)),
            )
        }
    }
}

@Composable
private fun WalkStepText(leg: Leg.Walk, last: Boolean, walkOnly: Boolean) {
    val t = LocalPiyo.current
    val title = when {
        walkOnly -> stringResource(R.string.walk_all_the_way, leg.meters, leg.toLabel)
        last -> stringResource(R.string.get_off_at, leg.toLabel)
        else -> stringResource(R.string.walk_to, leg.meters, leg.toLabel)
    }
    val detail = when {
        walkOnly -> stringResource(R.string.arrive_walking, leg.minutes)
        last -> stringResource(R.string.walk_final, leg.meters, leg.minutes, leg.toLabel)
        else -> stringResource(R.string.wait_corner, leg.minutes)
    }
    Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = t.ink)
    Text(detail, fontSize = 13.sp, color = t.muted)
    Text(stringResource(R.string.walk_straight_hint), fontSize = 12.sp, color = t.muted)
}

@Composable
private fun RideStepText(leg: Leg.Ride) {
    val t = LocalPiyo.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LineChip(leg.line, color = LineColors.colorOf(leg.line, leg.variant))
        Column {
            Text(
                "${leg.boardLabel} → ${leg.alightLabel}",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = t.ink,
            )
            if (leg.variant.branch.isNotBlank()) {
                Text(
                    stringResource(R.string.ride_branch, leg.variant.branch, leg.variant.headsign),
                    fontSize = 13.sp,
                    color = t.muted,
                )
            }
            Text(
                stringResource(R.string.ride_detail, Geo.formatKm(leg.meters.toDouble()), leg.minutes, leg.fareBs),
                fontSize = 13.sp,
                color = t.muted,
            )
        }
    }
}

@Composable
private fun ArrivedDialog(destinationLabel: String, onFinish: () -> Unit, onKeepGoing: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepGoing,
        title = { Text(stringResource(R.string.arrived_title, destinationLabel)) },
        text = { Text(stringResource(R.string.arrived_body)) },
        confirmButton = { TextButton(onClick = onFinish) { Text(stringResource(R.string.end_trip)) } },
        dismissButton = { TextButton(onClick = onKeepGoing) { Text(stringResource(R.string.keep_going)) } },
    )
}

@Composable
private fun LocationNeededDialog(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.location_needed_title)) },
        text = { Text(stringResource(R.string.location_needed_body)) },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )
}

private fun elapsedMinutes(startedAt: Long): Int =
    if (startedAt <= 0) 0 else minutesBetween(startedAt, System.currentTimeMillis())

private fun minutesBetween(startMs: Long, endMs: Long): Int = ((endMs - startMs) / 60_000L).toInt()

private fun Itinerary.toTripRecord(
    startedAt: Long,
    finishedAt: Long,
    originLabel: String,
    destinationLabel: String,
    arrived: Boolean,
): TripRecord {
    val origin = legs.first().from
    val destination = legs.last().to
    return TripRecord(
        id = "$id:$startedAt",
        startedAt = startedAt,
        finishedAt = finishedAt,
        originLabel = originLabel,
        destinationLabel = destinationLabel,
        originLat = origin.lat,
        originLng = origin.lng,
        destLat = destination.lat,
        destLng = destination.lng,
        lineIds = lines.map { it.lineId },
        lineDisplays = lines.map { it.display },
        plannedMinutes = totalMinutes,
        actualMinutes = minutesBetween(startedAt, finishedAt),
        walkMeters = walkMeters,
        transfers = transfers,
        fareBs = fareBs,
        arrived = arrived,
    )
}

internal fun centerOf(itinerary: Itinerary): LatLng {
    val points = itinerary.legs.flatMap { listOf(it.from, it.to) }
    return LatLng(points.map { it.lat }.average(), points.map { it.lng }.average())
}

/**
 * Rides in their line color, walks dashed; points for each boarding, the destination and the user
 * (the planned origin while [userPos] is unknown). No "stop" dots: micros stop on request.
 */
internal fun mapContentFor(
    itinerary: Itinerary,
    camera: MapCamera,
    dark: Boolean,
    userPos: LatLng?,
    userAccuracyM: Float? = null,
    colorOf: (Line, Variant?) -> Color,
): MapContent {
    val ink = if (dark) Color(0xFFF2F3F1) else Color(0xFF15191C)
    val accent = if (dark) Color(0xFFF6B45A) else Color(0xFFF2A33A)
    val lines = mutableListOf<MapLine>()
    val points = mutableListOf<MapPoint>()

    itinerary.legs.forEachIndexed { i, leg ->
        when (leg) {
            is Leg.Walk -> lines += MapLine("walk$i", listOf(leg.from, leg.to), ink, dashed = true)
            is Leg.Ride -> {
                val color = colorOf(leg.line, leg.variant)
                val kind = if (i == 1) MapPoint.Kind.ORIGIN else MapPoint.Kind.TRANSFER
                lines += MapLine("ride$i", leg.path, color)
                points += MapPoint("board$i", leg.from, color, kind)
            }
        }
    }
    points += MapPoint(
        "user",
        userPos ?: itinerary.legs.first().from,
        Color(0xFF2F7BF6),
        MapPoint.Kind.USER,
        accuracyM = if (userPos != null) userAccuracyM else null,
    )
    points += MapPoint("dest", itinerary.legs.last().to, accent, MapPoint.Kind.DESTINATION)
    return MapContent(camera, lines, points, dark)
}
