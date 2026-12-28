package dev.mobilespeak.mobilespeak

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Resource-backed vectors; state tint remains at each call site. */
internal object UiIcons {
    @Composable
    private fun themed(@DrawableRes classic: Int, @DrawableRes rounded: Int): ImageVector =
        ImageVector.vectorResource(if (palette.material) rounded else classic)

    val MemberBlock: ImageVector
        @Composable get() = themed(R.drawable.ic_member_block, R.drawable.msr_person_off)
    val MemberUnblock: ImageVector
        @Composable get() = themed(R.drawable.ic_member_unblock, R.drawable.msr_person_check)
    val MemberReport: ImageVector
        @Composable get() = themed(R.drawable.ic_member_report, R.drawable.msr_report)
    val Afk: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_afk)
    val Number: ImageVector
        @Composable get() = themed(R.drawable.ic_channels, R.drawable.msr_tag)
    val Poke: ImageVector
        @Composable get() = themed(R.drawable.ic_poke, R.drawable.msr_touch_app)
    val Plus: ImageVector
        @Composable get() = themed(R.drawable.ic_plus, R.drawable.msr_add)
    val Check: ImageVector
        @Composable get() = themed(R.drawable.ic_checkmark, R.drawable.msr_check)
    val More: ImageVector
        @Composable get() = themed(R.drawable.ic_more, R.drawable.msr_more_vert)
    val Pencil: ImageVector
        @Composable get() = themed(R.drawable.ic_pencil, R.drawable.msr_edit)
    val Trash: ImageVector
        @Composable get() = themed(R.drawable.ic_trash, R.drawable.msr_delete)
    val People: ImageVector
        @Composable get() = themed(R.drawable.ic_members, R.drawable.msr_group)
    val Gear: ImageVector
        @Composable get() = themed(R.drawable.ic_settings, R.drawable.msr_settings)
    val Mic: ImageVector
        @Composable get() = themed(R.drawable.ic_mic_on, R.drawable.msr_mic)
    val MicOff: ImageVector
        @Composable get() = themed(R.drawable.ic_mic_off, R.drawable.msr_mic_off)
    val Speaker: ImageVector
        @Composable get() = themed(R.drawable.ic_speaker_on, R.drawable.msr_volume_up)
    val SpeakerOff: ImageVector
        @Composable get() = themed(R.drawable.ic_speaker_off, R.drawable.msr_volume_off)
    val Wave: ImageVector
        @Composable get() = themed(R.drawable.ic_waveform, R.drawable.msr_graphic_eq)
    val DrawerHandle: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_drawer_handle)
    val ChannelReorderHandle: ImageVector
        @Composable get() = themed(R.drawable.ic_channel_reorder_handle, R.drawable.msr_drag_handle)
    val ServerEvents: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_server_events)

    val Chat: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.ic_channel_chat)
    val Send: ImageVector
        @Composable get() = themed(R.drawable.ic_send, R.drawable.msr_send)
    val ArrowDown: ImageVector
        @Composable get() = themed(R.drawable.ic_arrow_down, R.drawable.msr_arrow_downward)
    val LeftPanelOpen: ImageVector
        @Composable get() = themed(R.drawable.ic_panel_left, R.drawable.msr_left_panel_open)
    val LeftPanelClose: ImageVector
        @Composable get() = themed(R.drawable.ic_panel_left, R.drawable.msr_left_panel_close)
    val RightPanelOpen: ImageVector
        @Composable get() = themed(R.drawable.ic_panel_right, R.drawable.msr_right_panel_open)
    val RightPanelClose: ImageVector
        @Composable get() = themed(R.drawable.ic_panel_right, R.drawable.msr_right_panel_close)
    val Lock: ImageVector
        @Composable get() = themed(R.drawable.ic_lock, R.drawable.msr_lock)
    val Person: ImageVector
        @Composable get() = themed(R.drawable.ic_avatar_placeholder, R.drawable.msr_person)
    val Headphones: ImageVector
        @Composable get() = themed(R.drawable.ic_headphones, R.drawable.msr_headphones)
    val Error: ImageVector
        @Composable get() = themed(R.drawable.ic_error, R.drawable.msr_error)
    val ChevronRight: ImageVector
        @Composable get() = themed(R.drawable.ic_chevron_right, R.drawable.msr_chevron_right)
    val ChevronsUpDown: ImageVector
        @Composable get() = themed(R.drawable.ic_chevrons_up_down, R.drawable.msr_unfold_more)

    val Folder: ImageVector
        @Composable get() = themed(R.drawable.ic_folder, R.drawable.msr_folder)
    val File: ImageVector
        @Composable get() = themed(R.drawable.ic_file, R.drawable.msr_draft)
    val FileText: ImageVector
        @Composable get() = themed(R.drawable.ic_file_text, R.drawable.msr_description)
    val FileImage: ImageVector
        @Composable get() = themed(R.drawable.ic_file_image, R.drawable.msr_image)
    val FileAudio: ImageVector
        @Composable get() = themed(R.drawable.ic_file_audio, R.drawable.msr_audio_file)
    val FileArchive: ImageVector
        @Composable get() = themed(R.drawable.ic_file_archive, R.drawable.msr_folder_zip)
    val Upload: ImageVector
        @Composable get() = themed(R.drawable.ic_upload, R.drawable.msr_upload)
    val Download: ImageVector
        @Composable get() = themed(R.drawable.ic_download, R.drawable.msr_download)
    val Sort: ImageVector
        @Composable get() = themed(R.drawable.ic_sort, R.drawable.msr_sort)
    val Refresh: ImageVector
        @Composable get() = themed(R.drawable.ic_refresh, R.drawable.msr_refresh)
    val Info: ImageVector
        @Composable get() = themed(R.drawable.ic_info, R.drawable.msr_info)
    val Share: ImageVector
        @Composable get() = themed(R.drawable.ic_share, R.drawable.msr_share)

    // Only the Material error banner uses an icon for dismissal.
    val Close: ImageVector
        @Composable get() = ImageVector.vectorResource(R.drawable.msr_close)

    val Back: ImageVector
        @Composable get() = if (palette.material) ImageVector.vectorResource(R.drawable.msr_arrow_back) else classicBack

    private val classicBack = ImageVector.Builder("Back", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(addPathNodes("M15 3L6 12L15 21"), stroke = SolidColor(Color.White), strokeLineWidth = 1.65f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()
}
