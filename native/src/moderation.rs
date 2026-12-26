use crate::{
    receive_audio::{valid_identity, Session},
    Output,
};
use serde::{Deserialize, Serialize};
use serde_json::json;
use std::sync::{Arc, Mutex};
use tsclientlib::{
    data::Client, messages::c2s::OutComplainAddPart, prelude::*, ClientId, Connection,
    MessageHandle, OutCommandExt,
};

#[derive(Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub(crate) struct Block {
    pub server: String,
    pub uid: String,
    name: String,
    server_name: String,
}

#[derive(Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Target {
    connection_id: String,
    pub server: String,
    pub(crate) client: u16,
    token: String,
}

impl Target {
    pub fn valid(&self) -> bool {
        valid_identity(&self.server)
            && self.client != 0
            && !self.connection_id.is_empty()
            && self.connection_id.len() <= 128
            && !self.token.is_empty()
            && self.token.len() <= 64
    }
    pub fn current(&self, id: Option<&str>, server: Option<&str>) -> bool {
        Some(self.connection_id.as_str()) == id && Some(self.server.as_str()) == server
    }
    pub(crate) fn resolve<'a>(&self, con: &'a Connection, receive: &Session) -> Option<&'a Client> {
        let state = con.get_state().ok()?;
        let id = ClientId(self.client);
        if id == state.own_client
            || state.server.public_key.get_uid() != self.server
            || receive.fields(id).1 != Some(self.token.as_str())
        {
            return None;
        }
        state.clients.get(&id)
    }
    pub(crate) fn block(self, con: &Connection, receive: &Session, uid: String) -> Option<Block> {
        let member = self.resolve(con, receive)?;
        if member.uid.as_ref()?.as_ref().to_string() != uid {
            return None;
        }
        Some(Block {
            name: member.name.clone(),
            server_name: con.get_state().ok()?.server.name.clone(),
            server: self.server,
            uid,
        })
    }
    pub(crate) fn report(
        &self,
        con: &mut Connection,
        receive: &Session,
        database_id: u64,
        message: String,
    ) -> Result<MessageHandle, &'static str> {
        let member = self.resolve(con, receive).ok_or("changed")?;
        if member.database_id.0 != database_id {
            return Err("changed");
        }
        OutComplainAddPart {
            target_client_db_id: member.database_id,
            message: message.into(),
        }
        .to_packet()
        .send_with_result(con)
        .map_err(|_| "send")
    }
}

pub fn result(out: &Arc<Mutex<Output>>, request: &str, status: &str, detail: Option<String>) {
    out.lock().unwrap().event(
        json!({"type":"report_result", "request":request, "status":status, "detail":detail}),
    );
}
