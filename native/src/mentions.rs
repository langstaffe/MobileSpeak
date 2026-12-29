//! TS6 channel mentions are part of the normal text message. Only the editor
//! selection carries an identity; never infer a target from a typed nickname.
use serde::{Deserialize, Serialize};
use tsclientlib::{data::Connection, ClientId};

#[derive(Deserialize, Debug)]
pub struct Selection {
    start: usize,
    end: usize,
    client: u16,
    uid: String,
}

#[derive(Clone, Copy, Deserialize, Serialize, PartialEq, Debug)]
#[serde(rename_all = "lowercase")]
pub enum Mention {
    Personal,
    Everyone,
}

pub fn encode(
    text: &str,
    selections: &[Selection],
    channel: u64,
    state: &Connection,
) -> Result<String, &'static str> {
    if selections.is_empty() {
        return Ok(text.to_owned());
    }
    let mut result = String::new();
    let chars: Vec<_> = text.encode_utf16().collect();
    let mut pos = 0;
    for item in selections {
        let invalid = "user_connection_changed";
        let before = chars.get(pos..item.start).ok_or(invalid)?;
        let label = chars.get(item.start..item.end).ok_or(invalid)?;
        if label.first() != Some(&64) || label.len() < 2 {
            return Err(invalid);
        }
        result.push_str(&String::from_utf16(before).map_err(|_| invalid)?);
        if item.uid == "_"
            && item.client == 0
            && label.iter().copied().eq("@everyone".encode_utf16())
        {
            result.push_str("<@_|everyone>");
        } else {
            let id = ClientId(item.client);
            let client = state.clients.get(&id).ok_or("user_offline")?;
            if id == state.own_client
                || client.channel.0 != channel
                || item.uid.is_empty()
                || client
                    .uid
                    .as_ref()
                    .is_none_or(|uid| uid.as_ref().to_string() != item.uid)
            {
                return Err(invalid);
            }
            let name = client
                .name
                .replace('&', "&amp;")
                .replace('<', "&lt;")
                .replace('>', "&gt;")
                .replace('"', "&quot;")
                .replace('\'', "&#39;");
            result.push_str(&format!("<@{}|{}>", item.client, name));
        }
        pos = item.end;
        if result.len() > 8192 {
            return Err("message_send_failed");
        }
    }
    result.push_str(&String::from_utf16(&chars[pos..]).map_err(|_| "user_connection_changed")?);
    if result.len() > 8192 {
        return Err("message_send_failed");
    }
    Ok(result.trim().to_owned())
}

pub fn received(text: &str, state: &Connection) -> Option<Mention> {
    if !text.contains("<@") {
        return None;
    }
    let uid = state
        .clients
        .get(&state.own_client)?
        .uid
        .as_ref()
        .map(|v| v.as_ref().to_string());
    let id = state.own_client.0.to_string();
    let targets = crate::chat_format::mention_targets(text);
    if targets.iter().any(|s| s == &id || Some(s) == uid.as_ref()) {
        Some(Mention::Personal)
    } else if targets.iter().any(|s| s == "_") {
        Some(Mention::Everyone)
    } else {
        None
    }
}
