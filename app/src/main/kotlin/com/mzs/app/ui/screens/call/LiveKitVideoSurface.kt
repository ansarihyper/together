package com.mzs.app.ui.screens.call

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.livekit.android.compose.types.TrackReference
import io.livekit.android.compose.ui.ScaleType
import io.livekit.android.compose.ui.VideoTrackView
import io.livekit.android.room.Room
import io.livekit.android.room.participant.Participant
import io.livekit.android.room.track.Track

/**
 * Renders a LiveKit participant camera track using LiveKit's official Jetpack Compose
 * `VideoTrackView` component bound to our singleton `Room`.
 */
@Composable
fun LiveKitParticipantVideo(
    room: Room?,
    participant: Participant?,
    mirror: Boolean,
    scaleType: ScaleType = ScaleType.Fill,
    modifier: Modifier = Modifier,
) {
    val publication = participant?.getTrackPublication(Track.Source.CAMERA)
    val trackRef = remember(participant, publication, publication?.track, publication?.muted) {
        if (participant != null && publication != null && !publication.muted) {
            TrackReference(
                participant = participant,
                publication = publication,
                source = Track.Source.CAMERA,
            )
        } else {
            null
        }
    }

    if (room != null && trackRef != null) {
        VideoTrackView(
            trackReference = trackRef,
            room = room,
            mirror = mirror,
            scaleType = scaleType,
            modifier = modifier,
        )
    }
}
