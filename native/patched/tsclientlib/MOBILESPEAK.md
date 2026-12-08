# Fixed tsclientlib file-transfer cancellation patch

Source: ReSpeak/tsclientlib ee3bc6f45a7137db7793ba5593a321df400d53e5, tsclientlib crate.
MIT OR Apache-2.0; licenses included. Dependencies remain at the same revision.

The fixed upstream API owns TCP connection/key-write futures but exposes no cancellation.
Add `Connection::cancel_filetransfer`: tag these futures with their existing handle,
drop cancelled futures and already queued streams, and reject late transfer notifications.
Reuse of a handle clears its cancellation marker. No TeamSpeak wire command changes.
Both file-transfer ID allocation sites use wrapping addition to match the u16 wire field.

`Connection::set_connect_name` updates cached ConnectOptions for the installation profile.
It replaces a pending handshake future when the nickname changes (retaining the retry flag),
without disconnecting an established connection or modifying server-confirmed bookkeeping.
Online renames still use the existing standard client_update setter and MessageResult.
The core restores its saved reconnect intent after server name events; server/admin names
remain visible without overwriting the profile or triggering repeated online renames.

Selected parsed standard notifications travel with their bookkeeping changes as
`BookNotification`. This retains names, disconnect reasons, channel edit and move
boundaries, and explicit server- and channel-group assignments for the shared
server log. The queued shutdown notice remains available during reconnection.
The same notifications supply our existing kick error details. The sync wrapper
continues to deliver the corresponding bookkeeping events. Wire commands and the
bookkeeping used for sound cues are unchanged.

Standard ClientLeftView notifications may omit reasonid when a client disconnects.
For these parsed notifications only, a zero target channel and omitted reason are
exposed as Some(Reason::None) on the existing Client removal event. Explicit reasons,
typed messages, and synthetic removals from channel unsubscription remain unchanged;
this preserves the distinction needed for member-leave sounds without treating a
visibility refresh as a real departure. Wire parsing and commands are unchanged.

Cargo paths point to the fixed git revision. Upstream device/network test harness and dev
dependencies are omitted; cancellation regressions live in src/lib.rs and core media tests.
