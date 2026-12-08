//! Session-only history from ordered bookkeeping and its standard notifications.
use serde::Serialize;
use serde_json::{json, Value};
use std::{
    collections::{HashMap, VecDeque},
    sync::Arc,
};
use tsclientlib::{
    data::Connection,
    events::{Event, PropertyId, PropertyValue},
    messages::s2c::InClientLeftView,
    ChannelId, ClientId, HostMessageMode, InMessage, MessageTarget, Reason, ServerGroupId,
};

const LIMIT: usize = 500;

#[derive(Clone, Copy, Serialize)]
#[serde(rename_all = "snake_case")]
enum Kind {
    ClientConnected,
    ClientDisconnected,
    ClientMoved,
    ClientRenamed,
    ClientKicked,
    ClientBanned,
    ChannelCreated,
    ChannelDeleted,
    ChannelEdited,
    ChannelMoved,
    ServerGroupAdded,
    ServerGroupRemoved,
    ChannelGroupChanged,
    ServerEdited,
    ServerMessage,
}

#[derive(Serialize)]
pub(crate) struct Details {
    kind: Kind,
    key: &'static str,
    args: Vec<String>,
    actor: Option<String>,
    reason: Option<String>,
}

impl Details {
    fn new<const N: usize>(kind: Kind, key: &'static str, args: [String; N]) -> Self {
        Self {
            kind,
            key,
            args: args.into(),
            actor: None,
            reason: None,
        }
    }

    fn actor(mut self, actor: Option<&str>) -> Self {
        self.actor = actor
            .filter(|name| !name.trim().is_empty())
            .map(str::to_owned);
        self
    }

    fn reason(mut self, reason: Option<&str>) -> Self {
        self.reason = reason
            .filter(|text| !text.trim().is_empty())
            .map(str::to_owned);
        self
    }
}

#[derive(Serialize)]
struct Record {
    id: u64,
    timestamp: u64,
    #[serde(flatten)]
    details: Details,
}

#[derive(Clone, Default)]
pub(crate) struct Log {
    server_id: Option<String>,
    entries: VecDeque<Arc<Record>>,
    sequence: u64,
    dirty: bool,
}

impl Log {
    pub(crate) fn select(&mut self, server_id: Option<String>) -> bool {
        if self.server_id == server_id {
            return false;
        }
        self.server_id = server_id;
        self.entries.clear();
        self.dirty = true;
        true
    }

    pub(crate) fn append(&mut self, timestamp: u64, details: Vec<Details>) -> bool {
        if self.server_id.is_none() || details.is_empty() {
            return false;
        }
        for details in details {
            if self.entries.len() == LIMIT {
                self.entries.pop_front();
            }
            self.sequence += 1;
            self.entries.push_back(Arc::new(Record {
                id: self.sequence,
                timestamp,
                details,
            }));
        }
        self.dirty = true;
        true
    }

    pub(crate) fn take_update(&mut self) -> Option<Self> {
        std::mem::take(&mut self.dirty).then(|| self.clone())
    }

    pub(crate) fn snapshot(&self) -> Value {
        let entries: Vec<_> = self.entries.iter().map(Arc::as_ref).collect();
        json!({"serverId": self.server_id, "entries": entries})
    }
}

#[derive(Default)]
pub(crate) struct Tracker {
    own_client: Option<(ClientId, String)>,
}

impl Tracker {
    pub(crate) fn transport_closed(&mut self, timed_out: bool) -> Vec<Details> {
        self.own_client
            .take()
            .map(|(_, name)| departed(name, timed_out))
            .into_iter()
            .collect()
    }

    pub(crate) fn observe(
        &mut self,
        state: Option<&Connection>,
        events: &[Event],
        message: Option<&InMessage>,
    ) -> Vec<Details> {
        if let Some(state) = state {
            if let Some(client) = state.clients.get(&state.own_client) {
                self.own_client = Some((client.id, client.name.clone()));
            }
        }
        // The server shutdown notification is queued before the live book goes away.
        if let Some(InMessage::ClientLeftView(parts)) = message {
            return self.departures(state, events, parts);
        }
        let Some(state) = state else {
            return Vec::new();
        };

        use Kind::*;
        let mut result = Vec::new();
        let own = state.own_client;
        let client_name = |id: ClientId| {
            state
                .clients
                .get(&id)
                .map(|client| client.name.clone())
                .unwrap_or_else(|| format!("#{}", id.0))
        };
        let channel_name = |id| {
            state
                .channels
                .get(&id)
                .map(|channel| channel.name.clone())
                .unwrap_or_else(|| {
                    let ChannelId(id) = id;
                    format!("#{id}")
                })
        };
        let channel_group = |id| {
            state
                .channel_groups
                .get(&id)
                .map(|group| group.name.clone())
                .unwrap_or_else(|| {
                    let tsclientlib::ChannelGroupId(id) = id;
                    format!("#{id}")
                })
        };
        let server_group = |id: ServerGroupId| {
            state
                .server_groups
                .get(&id)
                .map(|group| group.name.clone())
                .unwrap_or_else(|| format!("#{}", id.0))
        };
        let membership_client = |id, name: &str| {
            if name.trim().is_empty() {
                client_name(id)
            } else {
                name.to_owned()
            }
        };
        if events.iter().any(|event| {
            matches!(
                event,
                Event::PropertyAdded {
                    id: PropertyId::Server,
                    ..
                }
            )
        }) {
            let server = &state.server;
            if !server.welcome_message.is_empty() {
                result.push(Details::new(
                    ServerMessage,
                    "server_event_message",
                    [server.welcome_message.clone()],
                ));
            }
            if !server.hostmessage.is_empty()
                && matches!(
                    server.hostmessage_mode,
                    HostMessageMode::Log | HostMessageMode::Modal
                )
            {
                result.push(Details::new(
                    ServerMessage,
                    "server_event_message",
                    [server.hostmessage.clone()],
                ));
            }
        }

        match message {
            Some(InMessage::ClientEnterView(parts)) => {
                for part in parts {
                    if part.reason == Reason::None
                        && part.source_channel_id.0 == 0
                        && part.target_channel_id.0 != 0
                        && part.client_id != own
                    {
                        result.push(Details::new(
                            ClientConnected,
                            "server_event_client_connected",
                            [part.name.clone()],
                        ));
                    } else if part.source_channel_id.0 != 0
                        && part.source_channel_id != part.target_channel_id
                    {
                        match part.reason {
                            Reason::None | Reason::Moved if part.target_channel_id.0 != 0 => result
                                .push(
                                    Details::new(
                                        ClientMoved,
                                        "server_event_client_moved",
                                        [part.name.clone(), channel_name(part.target_channel_id)],
                                    )
                                    .actor(
                                        part.invoker_name
                                            .as_deref()
                                            .filter(|_| part.invoker_id != Some(part.client_id)),
                                    ),
                                ),
                            Reason::KickChannel => result.push(
                                kicked(part.name.clone(), true).actor(part.invoker_name.as_deref()),
                            ),
                            _ => {}
                        }
                    }
                }
            }
            Some(InMessage::ClientMoved(parts)) => {
                let mut previous_channels = events
                    .iter()
                    .filter_map(|event| match event {
                        Event::PropertyChanged {
                            id: PropertyId::ClientChannel(id),
                            old: PropertyValue::ChannelId(old),
                            ..
                        } => Some((*id, *old)),
                        _ => None,
                    })
                    .peekable();
                for part in parts {
                    let previous = previous_channels
                        .next_if(|(id, _)| *id == part.client_id)
                        .map(|(_, channel)| channel);
                    let source = part.source_channel_id.or(previous);
                    let name = client_name(part.client_id);
                    let actor = part.invoker_name.as_deref();
                    if part.reason == Reason::KickChannel {
                        result.push(
                            kicked(name, true)
                                .actor(actor)
                                .reason(part.reason_message.as_deref()),
                        );
                    } else if matches!(part.reason, Reason::None | Reason::Moved)
                        && part.target_channel_id.0 != 0
                        && source.is_some_and(|id| id != part.target_channel_id)
                    {
                        result.push(
                            Details::new(
                                ClientMoved,
                                "server_event_client_moved",
                                [name, channel_name(part.target_channel_id)],
                            )
                            .actor(actor.filter(|_| part.invoker_id != Some(part.client_id))),
                        );
                    }
                }
            }
            // Effective lists include the implicit default group. The notification's
            // name is the member's nickname; resolve the group from its ID.
            Some(InMessage::ClientServerGroupAdded(parts)) => {
                for part in parts {
                    result.push(
                        Details::new(
                            ServerGroupAdded,
                            "server_event_server_group_added",
                            [
                                membership_client(part.client_id, &part.name),
                                server_group(part.server_group_id),
                            ],
                        )
                        .actor(Some(&part.invoker_name)),
                    );
                }
            }
            Some(InMessage::ClientServerGroupRemoved(parts)) => {
                for part in parts {
                    result.push(
                        Details::new(
                            ServerGroupRemoved,
                            "server_event_server_group_removed",
                            [
                                membership_client(part.client_id, &part.name),
                                server_group(part.server_group_id),
                            ],
                        )
                        .actor(Some(&part.invoker_name)),
                    );
                }
            }
            Some(InMessage::ClientChannelGroupChanged(parts)) => {
                let mut previous_groups = events
                    .iter()
                    .filter_map(|event| match event {
                        Event::PropertyChanged {
                            id: PropertyId::ClientChannelGroup(id),
                            old: PropertyValue::ChannelGroupId(old),
                            ..
                        } => Some((*id, *old)),
                        _ => None,
                    })
                    .peekable();
                for part in parts {
                    let previous = previous_groups
                        .next_if(|(id, _)| *id == part.client_id)
                        .map(|(_, group)| group);
                    let explicit = part.invoker_id.0 != 0 && !part.invoker_name.trim().is_empty();
                    if explicit || previous.is_some_and(|old| old != part.channel_group) {
                        result.push(
                            Details::new(
                                ChannelGroupChanged,
                                "server_event_channel_group_changed",
                                [
                                    client_name(part.client_id),
                                    channel_group(part.channel_group),
                                ],
                            )
                            .actor(explicit.then_some(part.invoker_name.as_str())),
                        );
                    }
                }
            }
            Some(InMessage::ChannelCreated(parts)) => {
                for part in parts {
                    result.push(
                        Details::new(
                            ChannelCreated,
                            "server_event_channel_created",
                            [part.name.clone()],
                        )
                        .actor(Some(&part.invoker_name)),
                    );
                }
            }
            Some(InMessage::ChannelDeleted(parts)) => {
                for part in parts {
                    let name = events
                        .iter()
                        .find_map(|event| match event {
                            Event::PropertyRemoved {
                                id: PropertyId::Channel(id),
                                old: PropertyValue::Channel(channel),
                                ..
                            } if *id == part.channel_id => Some(channel.name.clone()),
                            _ => None,
                        })
                        .unwrap_or_else(|| channel_name(part.channel_id));
                    result.push(
                        Details::new(ChannelDeleted, "server_event_channel_deleted", [name])
                            .actor(Some(&part.invoker_name)),
                    );
                }
            }
            Some(InMessage::ChannelEdited(parts)) => {
                for part in parts {
                    if part.reason == Reason::Channeledit {
                        result.push(
                            Details::new(
                                ChannelEdited,
                                "server_event_channel_edited",
                                [part
                                    .name
                                    .clone()
                                    .unwrap_or_else(|| channel_name(part.channel_id))],
                            )
                            .actor(part.invoker_name.as_deref()),
                        );
                    }
                }
            }
            Some(InMessage::ChannelMoved(parts)) => {
                for part in parts {
                    result.push(
                        Details::new(
                            ChannelMoved,
                            "server_event_channel_moved",
                            [channel_name(part.channel_id)],
                        )
                        .actor(Some(&part.invoker_name)),
                    );
                }
            }
            Some(InMessage::ServerEdited(parts)) => {
                for part in parts {
                    result.push(
                        Details::new(ServerEdited, "server_event_server_edited", [])
                            .actor(Some(&part.invoker_name)),
                    );
                }
            }
            _ => {}
        }

        // The book already contains the final values for all parts of the notification.
        // In reverse order, the next change's old value is this change's new value.
        let property_start = result.len();
        let mut next_names = HashMap::new();
        let mut next_groups = HashMap::new();
        for event in events.iter().rev() {
            match event {
                Event::Message {
                    target: MessageTarget::Server,
                    invoker,
                    message,
                } => {
                    let details = if invoker.name.trim().is_empty() {
                        Details::new(ServerMessage, "server_event_message", [message.clone()])
                    } else {
                        Details::new(
                            ServerMessage,
                            "server_event_broadcast",
                            [invoker.name.clone(), message.clone()],
                        )
                    };
                    result.push(details);
                }
                Event::PropertyChanged {
                    id: PropertyId::ClientName(id),
                    old: PropertyValue::String(old),
                    ..
                } => {
                    let name = next_names
                        .insert(*id, old.as_str())
                        .or_else(|| state.clients.get(id).map(|client| client.name.as_str()));
                    if let Some(name) = name.filter(|name| !old.is_empty() && old != *name) {
                        result.push(Details::new(
                            ClientRenamed,
                            "server_event_client_renamed",
                            [old.clone(), name.to_owned()],
                        ));
                    }
                }
                Event::PropertyChanged {
                    id: PropertyId::ClientChannelGroup(id),
                    old: PropertyValue::ChannelGroupId(old),
                    ..
                } if !matches!(message, Some(InMessage::ClientChannelGroupChanged(_))) => {
                    let previous = next_groups.insert(*id, *old);
                    if let Some(client) = state.clients.get(id) {
                        let group = previous.unwrap_or(client.channel_group);
                        if group != *old {
                            let name = next_names.get(id).copied().unwrap_or(&client.name);
                            result.push(Details::new(
                                ChannelGroupChanged,
                                "server_event_channel_group_changed",
                                [name.to_owned(), channel_group(group)],
                            ));
                        }
                    }
                }
                _ => {}
            }
        }
        result[property_start..].reverse();
        result
    }

    fn departures(
        &mut self,
        state: Option<&Connection>,
        events: &[Event],
        parts: &InClientLeftView,
    ) -> Vec<Details> {
        let mut result = Vec::new();
        for part in parts {
            let old = events.iter().find_map(|event| match event {
                Event::PropertyRemoved {
                    id: PropertyId::Client(id),
                    old: PropertyValue::Client(client),
                    ..
                } if *id == part.client_id => Some(client.name.as_str()),
                _ => None,
            });
            let tracked = self
                .own_client
                .as_ref()
                .filter(|(id, _)| *id == part.client_id);
            let name = old
                .or_else(|| {
                    state
                        .and_then(|state| state.clients.get(&part.client_id))
                        .map(|client| client.name.as_str())
                })
                .or_else(|| tracked.map(|(_, name)| name.as_str()))
                .map_or_else(|| format!("#{}", part.client_id.0), str::to_owned);
            let moved = part.target_channel_id.0 != 0;
            let actor = part.invoker_name.as_deref();
            let entry = match part.reason.unwrap_or(Reason::None) {
                Reason::KickChannel => kicked(name, true).actor(actor),
                Reason::KickServer => kicked(name, false).actor(actor),
                Reason::KickServerBan => {
                    Details::new(Kind::ClientBanned, "server_event_client_banned", [name])
                        .actor(actor)
                }
                Reason::LostConnection => departed(name, true),
                Reason::None | Reason::Moved
                    if moved && part.target_channel_id != part.source_channel_id =>
                {
                    let channel = state
                        .and_then(|state| state.channels.get(&part.target_channel_id))
                        .map_or_else(
                            || format!("#{}", part.target_channel_id.0),
                            |channel| channel.name.clone(),
                        );
                    Details::new(
                        Kind::ClientMoved,
                        "server_event_client_moved",
                        [name, channel],
                    )
                    .actor(actor.filter(|_| part.invoker_id != Some(part.client_id)))
                }
                Reason::None
                | Reason::Clientdisconnect
                | Reason::Serverstop
                | Reason::ClientdisconnectServerShutdown
                    if !moved =>
                {
                    departed(name, false)
                }
                _ => continue,
            };
            if tracked.is_some() && !moved && !matches!(part.reason, Some(Reason::KickChannel)) {
                self.own_client = None;
            }
            result.push(entry.reason(part.reason_message.as_deref()));
        }
        result
    }
}

fn departed(name: String, timed_out: bool) -> Details {
    let key = if timed_out {
        "server_event_client_timeout"
    } else {
        "server_event_client_disconnected"
    };
    Details::new(Kind::ClientDisconnected, key, [name])
}

fn kicked(name: String, channel: bool) -> Details {
    let key = if channel {
        "server_event_client_kicked_channel"
    } else {
        "server_event_client_kicked_server"
    };
    Details::new(Kind::ClientKicked, key, [name])
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn log_keeps_the_latest_500_once_per_update_and_clears_on_session_change() {
        let mut log = Log::default();
        assert!(log.take_update().is_none());
        assert!(log.select(Some("server-a".into())));
        for index in 0..505 {
            assert!(log.append(
                index,
                vec![Details::new(
                    Kind::ServerMessage,
                    "server_event_message",
                    [index.to_string()]
                )]
            ));
        }
        let batch = log.take_update().unwrap().snapshot();
        let entries = batch["entries"].as_array().unwrap();
        assert_eq!(entries.len(), 500);
        assert_eq!(entries[0]["timestamp"], 5);
        assert_eq!(entries[0]["id"], 6);
        assert_eq!(entries[499]["timestamp"], 504);
        assert_eq!(entries[499]["id"], 505);
        assert!(!log.select(Some("server-a".into())));
        assert!(log.take_update().is_none());
        assert_eq!(log.snapshot(), batch);
        assert!(log.select(None));
        assert_eq!(
            log.take_update().unwrap().snapshot(),
            json!({"serverId": null, "entries": []})
        );
        assert!(log.select(Some("server-a".into())));
        assert!(log.snapshot()["entries"].as_array().unwrap().is_empty());
    }
}
