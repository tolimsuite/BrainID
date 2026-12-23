use async_trait::async_trait;
use redis::aio::ConnectionManager;
use thiserror::Error;

use crate::api_models::access_token::AccessToken;

pub const OPENAPI_TOKEN_KEY_PREFIX: &str = "brainid:openapi:access_token:";
pub const INDEX_KEY_PREFIX: &str = "brainid:openapi:index:";
pub const ACCESS_TOKEN_EXPIRES_IN: i32 = 7200;

pub fn access_token_key(token: &str) -> String {
    format!("{OPENAPI_TOKEN_KEY_PREFIX}{token}")
}

pub fn index_key(client_id: &str) -> String {
    format!("{INDEX_KEY_PREFIX}{client_id}")
}

#[derive(Debug, Error)]
pub enum AccessTokenStoreError {
    #[error("redis error: {0}")]
    Redis(#[from] redis::RedisError),
    #[error("invalid java serialized access token: {0}")]
    JavaSerialization(String),
    #[error("invalid access token lifetime: {0}")]
    InvalidLifetime(i32),
}

#[async_trait]
pub trait AccessTokenStore: Send + Sync {
    async fn save(&self, token: &AccessToken) -> Result<(), AccessTokenStoreError>;
    async fn delete_by_token(&self, token: &str) -> Result<(), AccessTokenStoreError>;
    async fn find_by_token(
        &self,
        token: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError>;
    async fn find_by_client_id(
        &self,
        client_id: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError>;
    async fn find_remaining_expires_in(&self, token: &str) -> Result<i64, AccessTokenStoreError>;
}

pub struct RedisAccessTokenStore {
    connection: ConnectionManager,
}

impl RedisAccessTokenStore {
    pub fn new(connection: ConnectionManager) -> Self {
        Self { connection }
    }

    async fn get_bytes(&self, key: &str) -> Result<Option<Vec<u8>>, AccessTokenStoreError> {
        let mut connection = self.connection.clone();
        let value: Option<Vec<u8>> = redis::cmd("GET")
            .arg(jdk::encode_string(key))
            .query_async(&mut connection)
            .await?;
        Ok(value)
    }

    async fn get_string(&self, key: &str) -> Result<Option<String>, AccessTokenStoreError> {
        match self.get_bytes(key).await? {
            Some(bytes) => jdk::decode_string(&bytes)
                .map(Some)
                .map_err(AccessTokenStoreError::JavaSerialization),
            None => Ok(None),
        }
    }

    async fn get_token(&self, token: &str) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        match self.get_bytes(&access_token_key(token)).await? {
            Some(bytes) => jdk::decode_access_token(&bytes)
                .map(Some)
                .map_err(AccessTokenStoreError::JavaSerialization),
            None => Ok(None),
        }
    }
}

#[async_trait]
impl AccessTokenStore for RedisAccessTokenStore {
    async fn save(&self, token: &AccessToken) -> Result<(), AccessTokenStoreError> {
        let lifetime = u64::try_from(token.expires_in)
            .ok()
            .filter(|value| *value > 0)
            .ok_or(AccessTokenStoreError::InvalidLifetime(token.expires_in))?;
        let index_name = jdk::encode_string(&index_key(&token.client_id));
        let index_value = jdk::encode_string(&token.value);
        let token_name = jdk::encode_string(&access_token_key(&token.value));
        let token_value = jdk::encode_access_token(token);
        let mut connection = self.connection.clone();
        let _: String = redis::cmd("SET")
            .arg(index_name)
            .arg(index_value)
            .arg("EX")
            .arg(lifetime)
            .query_async(&mut connection)
            .await?;
        let _: String = redis::cmd("SET")
            .arg(token_name)
            .arg(token_value)
            .arg("EX")
            .arg(lifetime)
            .query_async(&mut connection)
            .await?;
        Ok(())
    }

    async fn delete_by_token(&self, token: &str) -> Result<(), AccessTokenStoreError> {
        let Some(access_token) = self.get_token(token).await? else {
            return Ok(());
        };
        let mut connection = self.connection.clone();
        let _: i64 = redis::cmd("DEL")
            .arg(jdk::encode_string(&index_key(&access_token.client_id)))
            .arg(jdk::encode_string(&access_token_key(token)))
            .query_async(&mut connection)
            .await?;
        Ok(())
    }

    async fn find_by_token(
        &self,
        token: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        self.get_token(token).await
    }

    async fn find_by_client_id(
        &self,
        client_id: &str,
    ) -> Result<Option<AccessToken>, AccessTokenStoreError> {
        let Some(token) = self.get_string(&index_key(client_id)).await? else {
            return Ok(None);
        };
        if token.is_empty() {
            return Ok(None);
        }
        self.get_token(&token).await
    }

    async fn find_remaining_expires_in(&self, token: &str) -> Result<i64, AccessTokenStoreError> {
        let mut connection = self.connection.clone();
        let remaining: i64 = redis::cmd("TTL")
            .arg(jdk::encode_string(&access_token_key(token)))
            .query_async(&mut connection)
            .await?;
        Ok(remaining)
    }
}

/// Minimal Java ObjectStream codec for the RedisTemplate default JdkSerializationRedisSerializer.
mod jdk {
    use std::collections::BTreeMap;
    use std::rc::Rc;

    use super::AccessToken;

    const STREAM_MAGIC: [u8; 4] = [0xac, 0xed, 0x00, 0x05];
    const TC_NULL: u8 = 0x70;
    const TC_REFERENCE: u8 = 0x71;
    const TC_CLASSDESC: u8 = 0x72;
    const TC_OBJECT: u8 = 0x73;
    const TC_STRING: u8 = 0x74;
    const TC_BLOCKDATA: u8 = 0x77;
    const TC_ENDBLOCKDATA: u8 = 0x78;
    const TC_BLOCKDATALONG: u8 = 0x7a;
    const SC_WRITE_METHOD: u8 = 0x01;
    const BASE_WIRE_HANDLE: u32 = 0x7e0000;

    const ACCESS_TOKEN_CLASS: &str = "cn.tolim.brainid.openapi.authorization.AccessToken";
    const ACCESS_TOKEN_SERIAL_VERSION_UID: [u8; 8] =
        [0x2d, 0x83, 0x9d, 0xe8, 0x1c, 0x47, 0x35, 0xe8];
    const INTEGER_SERIAL_VERSION_UID: [u8; 8] = [0x12, 0xe2, 0xa0, 0xa4, 0xf7, 0x81, 0x87, 0x38];
    const NUMBER_SERIAL_VERSION_UID: [u8; 8] = [0x86, 0xac, 0x95, 0x1d, 0x0b, 0x94, 0xe0, 0x8b];

    pub fn encode_string(value: &str) -> Vec<u8> {
        let mut out = STREAM_MAGIC.to_vec();
        out.push(TC_STRING);
        write_utf(&mut out, value);
        out
    }

    pub fn decode_string(bytes: &[u8]) -> Result<String, String> {
        let mut reader = Reader::new(bytes)?;
        let value = reader.read_content()?;
        if reader.position != bytes.len() {
            return Err("trailing bytes after java serialized string".to_string());
        }
        match value {
            Value::String(text) => Ok(text),
            other => Err(format!("expected java serialized string, got {other:?}")),
        }
    }

    pub fn encode_access_token(token: &AccessToken) -> Vec<u8> {
        let mut out = STREAM_MAGIC.to_vec();
        out.extend_from_slice(&[TC_OBJECT, TC_CLASSDESC]);
        write_utf(&mut out, ACCESS_TOKEN_CLASS);
        out.extend_from_slice(&ACCESS_TOKEN_SERIAL_VERSION_UID);
        out.extend_from_slice(&[0x02, 0x00, 0x03]);
        out.push(b'L');
        write_utf(&mut out, "clientId");
        out.push(TC_STRING);
        write_utf(&mut out, "Ljava/lang/String;");
        out.push(b'L');
        write_utf(&mut out, "expiresIn");
        out.push(TC_STRING);
        write_utf(&mut out, "Ljava/lang/Integer;");
        out.push(b'L');
        write_utf(&mut out, "value");
        out.extend_from_slice(&[TC_REFERENCE, 0x00, 0x7e, 0x00, 0x01]);
        out.extend_from_slice(&[TC_ENDBLOCKDATA, TC_NULL]);
        out.push(TC_STRING);
        write_utf(&mut out, &token.client_id);
        out.extend_from_slice(&[TC_OBJECT, TC_CLASSDESC]);
        write_utf(&mut out, "java.lang.Integer");
        out.extend_from_slice(&INTEGER_SERIAL_VERSION_UID);
        out.extend_from_slice(&[0x02, 0x00, 0x01, b'I']);
        write_utf(&mut out, "value");
        out.push(TC_ENDBLOCKDATA);
        out.push(TC_CLASSDESC);
        write_utf(&mut out, "java.lang.Number");
        out.extend_from_slice(&NUMBER_SERIAL_VERSION_UID);
        out.extend_from_slice(&[0x02, 0x00, 0x00, TC_ENDBLOCKDATA, TC_NULL]);
        out.extend_from_slice(&token.expires_in.to_be_bytes());
        out.push(TC_STRING);
        write_utf(&mut out, &token.value);
        out
    }

    pub fn decode_access_token(bytes: &[u8]) -> Result<AccessToken, String> {
        let mut reader = Reader::new(bytes)?;
        let value = reader.read_content()?;
        if reader.position != bytes.len() {
            return Err("trailing bytes after java serialized access token".to_string());
        }
        let Value::Object { class, mut fields } = value else {
            return Err("expected java serialized object".to_string());
        };
        if class != ACCESS_TOKEN_CLASS {
            return Err(format!("unexpected access token class {class}"));
        }
        let client_id = match fields.remove("clientId") {
            Some(Value::String(value)) => value,
            _ => return Err("missing clientId".to_string()),
        };
        let value = match fields.remove("value") {
            Some(Value::String(value)) => value,
            _ => return Err("missing value".to_string()),
        };
        let expires_in = match fields.remove("expiresIn") {
            Some(Value::Object { class, mut fields }) if class == "java.lang.Integer" => {
                match fields.remove("value") {
                    Some(Value::Int(value)) => value,
                    _ => return Err("invalid expiresIn".to_string()),
                }
            }
            _ => return Err("missing expiresIn".to_string()),
        };
        Ok(AccessToken {
            client_id,
            value,
            expires_in,
        })
    }

    fn write_utf(out: &mut Vec<u8>, value: &str) {
        let encoded = modified_utf8(value);
        let length =
            u16::try_from(encoded.len()).expect("java serialized string exceeds 65535 bytes");
        out.extend_from_slice(&length.to_be_bytes());
        out.extend_from_slice(&encoded);
    }

    fn modified_utf8(value: &str) -> Vec<u8> {
        let mut out = Vec::with_capacity(value.len());
        for unit in value.encode_utf16() {
            match unit {
                0x0001..=0x007f => out.push(unit as u8),
                0x0000 | 0x0080..=0x07ff => {
                    out.push(0xc0 | ((unit >> 6) as u8));
                    out.push(0x80 | ((unit & 0x3f) as u8));
                }
                _ => {
                    out.push(0xe0 | ((unit >> 12) as u8));
                    out.push(0x80 | (((unit >> 6) & 0x3f) as u8));
                    out.push(0x80 | ((unit & 0x3f) as u8));
                }
            }
        }
        out
    }

    fn read_modified_utf8(bytes: &[u8]) -> Result<String, String> {
        let mut units = Vec::with_capacity(bytes.len());
        let mut index = 0;
        while index < bytes.len() {
            match bytes[index] {
                0x01..=0x7f => {
                    units.push(u16::from(bytes[index]));
                    index += 1;
                }
                0xc0..=0xdf => {
                    let second = *bytes
                        .get(index + 1)
                        .ok_or("truncated modified utf-8 sequence")?;
                    if second & 0xc0 != 0x80 {
                        return Err("invalid modified utf-8 continuation byte".to_string());
                    }
                    units.push((u16::from(bytes[index] & 0x1f) << 6) | u16::from(second & 0x3f));
                    index += 2;
                }
                0xe0..=0xef => {
                    let second = *bytes
                        .get(index + 1)
                        .ok_or("truncated modified utf-8 sequence")?;
                    let third = *bytes
                        .get(index + 2)
                        .ok_or("truncated modified utf-8 sequence")?;
                    if second & 0xc0 != 0x80 || third & 0xc0 != 0x80 {
                        return Err("invalid modified utf-8 continuation byte".to_string());
                    }
                    units.push(
                        (u16::from(bytes[index] & 0x0f) << 12)
                            | ((u16::from(second & 0x3f)) << 6)
                            | u16::from(third & 0x3f),
                    );
                    index += 3;
                }
                other => return Err(format!("invalid modified utf-8 lead byte 0x{other:02x}")),
            }
        }
        String::from_utf16(&units).map_err(|error| error.to_string())
    }

    #[derive(Debug, Clone, PartialEq)]
    enum Value {
        Null,
        Int(i32),
        String(String),
        Object {
            class: String,
            fields: BTreeMap<String, Value>,
        },
    }

    #[derive(Debug, Clone)]
    struct FieldDesc {
        kind: u8,
        name: String,
    }

    #[derive(Debug, Clone)]
    struct ClassDesc {
        name: String,
        flags: u8,
        fields: Vec<FieldDesc>,
        super_desc: Option<Rc<ClassDesc>>,
    }

    #[derive(Debug, Clone)]
    enum Handle {
        Value(Value),
        ClassDesc(Rc<ClassDesc>),
    }

    struct Reader<'a> {
        data: &'a [u8],
        position: usize,
        handles: Vec<Handle>,
    }

    impl<'a> Reader<'a> {
        fn new(data: &'a [u8]) -> Result<Self, String> {
            if !data.starts_with(&STREAM_MAGIC) {
                return Err("missing java serialization stream header".to_string());
            }
            Ok(Self {
                data,
                position: STREAM_MAGIC.len(),
                handles: Vec::new(),
            })
        }

        fn take(&mut self, length: usize) -> Result<&'a [u8], String> {
            let end = self
                .position
                .checked_add(length)
                .ok_or("java serialization position overflow")?;
            let slice = self.data.get(self.position..end).ok_or_else(|| {
                format!(
                    "truncated java serialization stream at byte {}",
                    self.position
                )
            })?;
            self.position = end;
            Ok(slice)
        }

        fn read_u8(&mut self) -> Result<u8, String> {
            Ok(self.take(1)?[0])
        }

        fn read_u16(&mut self) -> Result<u16, String> {
            let bytes = self.take(2)?;
            Ok(u16::from_be_bytes([bytes[0], bytes[1]]))
        }

        fn read_u32(&mut self) -> Result<u32, String> {
            let bytes = self.take(4)?;
            Ok(u32::from_be_bytes([bytes[0], bytes[1], bytes[2], bytes[3]]))
        }

        fn read_i32(&mut self) -> Result<i32, String> {
            let bytes = self.take(4)?;
            Ok(i32::from_be_bytes([bytes[0], bytes[1], bytes[2], bytes[3]]))
        }

        fn read_utf(&mut self) -> Result<String, String> {
            let length = usize::from(self.read_u16()?);
            let bytes = self.take(length)?;
            read_modified_utf8(bytes)
        }

        fn assign(&mut self, handle: Handle) -> u32 {
            let id = BASE_WIRE_HANDLE + self.handles.len() as u32;
            self.handles.push(handle);
            id
        }

        fn lookup(&self, handle: u32) -> Result<Handle, String> {
            let index = handle
                .checked_sub(BASE_WIRE_HANDLE)
                .ok_or("invalid java serialization handle")? as usize;
            self.handles
                .get(index)
                .cloned()
                .ok_or_else(|| format!("unknown java serialization handle 0x{handle:x}"))
        }

        fn read_content(&mut self) -> Result<Value, String> {
            let tag = self.read_u8()?;
            match tag {
                TC_NULL => Ok(Value::Null),
                TC_STRING => {
                    let text = self.read_utf()?;
                    self.assign(Handle::Value(Value::String(text.clone())));
                    Ok(Value::String(text))
                }
                TC_REFERENCE => {
                    let handle = self.read_u32()?;
                    match self.lookup(handle)? {
                        Handle::Value(value) => Ok(value),
                        Handle::ClassDesc(_) => {
                            Err("unexpected class descriptor reference in content".to_string())
                        }
                    }
                }
                TC_OBJECT => self.read_object(),
                other => Err(format!(
                    "unsupported java serialization tag 0x{other:02x} at byte {}",
                    self.position - 1
                )),
            }
        }

        fn read_object(&mut self) -> Result<Value, String> {
            let Some(desc) = self.read_class_desc()? else {
                return Err("java serialized object has no class descriptor".to_string());
            };
            let placeholder_index = self.handles.len();
            self.assign(Handle::Value(Value::Null));
            let mut chain: Vec<Rc<ClassDesc>> = Vec::new();
            let mut current = Some(desc.clone());
            while let Some(entry) = current {
                current = entry.super_desc.clone();
                chain.push(entry);
            }
            let mut fields = BTreeMap::new();
            for entry in chain.iter().rev() {
                for field in &entry.fields {
                    let value = match field.kind {
                        b'I' => Value::Int(self.read_i32()?),
                        b'L' | b'[' => self.read_content()?,
                        other => {
                            return Err(format!(
                                "unsupported java serialization field type {}",
                                other as char
                            ));
                        }
                    };
                    fields.insert(field.name.clone(), value);
                }
                if entry.flags & SC_WRITE_METHOD != 0 {
                    self.skip_annotations()?;
                }
            }
            let value = Value::Object {
                class: desc.name.clone(),
                fields,
            };
            self.handles[placeholder_index] = Handle::Value(value.clone());
            Ok(value)
        }

        fn read_class_desc(&mut self) -> Result<Option<Rc<ClassDesc>>, String> {
            let tag = self.read_u8()?;
            match tag {
                TC_NULL => Ok(None),
                TC_REFERENCE => {
                    let handle = self.read_u32()?;
                    match self.lookup(handle)? {
                        Handle::ClassDesc(desc) => Ok(Some(desc)),
                        Handle::Value(_) => {
                            Err("unexpected value reference in class descriptor".to_string())
                        }
                    }
                }
                TC_CLASSDESC => {
                    let placeholder = Rc::new(ClassDesc {
                        name: String::new(),
                        flags: 0,
                        fields: Vec::new(),
                        super_desc: None,
                    });
                    let handle = self.assign(Handle::ClassDesc(placeholder));
                    let name = self.read_utf()?;
                    let _serial_version_uid = self.take(8)?;
                    let flags = self.read_u8()?;
                    let field_count = self.read_u16()?;
                    let mut fields = Vec::with_capacity(usize::from(field_count));
                    for _ in 0..field_count {
                        let kind = self.read_u8()?;
                        let field_name = self.read_utf()?;
                        if kind == b'L' || kind == b'[' {
                            match self.read_content()? {
                                Value::String(_) => {}
                                other => {
                                    return Err(format!(
                                        "invalid class descriptor field type {other:?}"
                                    ));
                                }
                            }
                        }
                        fields.push(FieldDesc {
                            kind,
                            name: field_name,
                        });
                    }
                    self.skip_annotations()?;
                    let super_desc = self.read_class_desc()?;
                    let completed = Rc::new(ClassDesc {
                        name,
                        flags,
                        fields,
                        super_desc,
                    });
                    let index = (handle - BASE_WIRE_HANDLE) as usize;
                    self.handles[index] = Handle::ClassDesc(completed.clone());
                    Ok(Some(completed))
                }
                other => Err(format!(
                    "unsupported java serialization class descriptor tag 0x{other:02x}"
                )),
            }
        }

        fn skip_annotations(&mut self) -> Result<(), String> {
            loop {
                let tag = *self
                    .data
                    .get(self.position)
                    .ok_or("truncated java serialization annotation data")?;
                match tag {
                    TC_ENDBLOCKDATA => {
                        self.position += 1;
                        return Ok(());
                    }
                    TC_BLOCKDATA => {
                        self.position += 1;
                        let length = usize::from(self.read_u8()?);
                        self.take(length)?;
                    }
                    TC_BLOCKDATALONG => {
                        self.position += 1;
                        let length = self.read_u32()? as usize;
                        self.take(length)?;
                    }
                    _ => {
                        self.read_content()?;
                    }
                }
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    const GOLDEN_TOKEN: &str = "zKKD1g_djOCuiRBi2CfHh59eqn0mTLtlMgiFLcCsGYGnITuTyAJ6mOB_NIJhSb5NN0agbmNmxzbisrqqAJOzWCj1QSWdVqFxux8i4bqRpuLZXD1-pZzCO-QR0GHBXEUv";
    const GOLDEN_INDEX_KEY_HEX: &str = "aced000574002b627261696e69643a6f70656e6170693a696e6465783a72745f6f70656e6170695f6532655f636c69656e74";
    const GOLDEN_INDEX_VALUE_HEX: &str = "aced00057400807a4b4b4431675f646a4f4375695242693243664868353965716e306d544c746c4d6769464c6343734759476e4954755479414a366d4f425f4e494a685362354e4e306167626d4e6d787a626973727171414a4f7a57436a315153576456714678757838693462715270754c5a5844312d705a7a434f2d51523047484258455576";
    const GOLDEN_TOKEN_KEY_HEX: &str = "aced000574009d627261696e69643a6f70656e6170693a6163636573735f746f6b656e3a7a4b4b4431675f646a4f4375695242693243664868353965716e306d544c746c4d6769464c6343734759476e4954755479414a366d4f425f4e494a685362354e4e306167626d4e6d787a626973727171414a4f7a57436a315153576456714678757838693462715270754c5a5844312d705a7a434f2d51523047484258455576";
    const GOLDEN_ACCESS_TOKEN_HEX: &str = "aced000573720032636e2e746f6c696d2e627261696e69642e6f70656e6170692e617574686f72697a6174696f6e2e416363657373546f6b656e2d839de81c4735e80200034c0008636c69656e7449647400124c6a6176612f6c616e672f537472696e673b4c000965787069726573496e7400134c6a6176612f6c616e672f496e74656765723b4c000576616c756571007e0001787074001572745f6f70656e6170695f6532655f636c69656e74737200116a6176612e6c616e672e496e746567657212e2a0a4f781873802000149000576616c7565787200106a6176612e6c616e672e4e756d62657286ac951d0b94e08b020000787000001c207400807a4b4b4431675f646a4f4375695242693243664868353965716e306d544c746c4d6769464c6343734759476e4954755479414a366d4f425f4e494a685362354e4e306167626d4e6d787a626973727171414a4f7a57436a315153576456714678757838693462715270754c5a5844312d705a7a434f2d51523047484258455576";

    fn from_hex(text: &str) -> Vec<u8> {
        assert_eq!(text.len() % 2, 0);
        (0..text.len())
            .step_by(2)
            .map(|index| u8::from_str_radix(&text[index..index + 2], 16).unwrap())
            .collect()
    }

    fn golden_access_token() -> AccessToken {
        AccessToken::new("rt_openapi_e2e_client", GOLDEN_TOKEN, 7200)
    }

    #[test]
    fn redis_keys_match_the_java_store_prefixes() {
        assert_eq!(
            access_token_key("token-value"),
            "brainid:openapi:access_token:token-value"
        );
        assert_eq!(index_key("client-id"), "brainid:openapi:index:client-id");
        assert_eq!(ACCESS_TOKEN_EXPIRES_IN, 7200);
    }

    #[test]
    fn serializes_strings_like_jdk_serialization_redis_serializer() {
        assert_eq!(
            jdk::encode_string(&index_key("rt_openapi_e2e_client")),
            from_hex(GOLDEN_INDEX_KEY_HEX)
        );
        assert_eq!(
            jdk::encode_string(GOLDEN_TOKEN),
            from_hex(GOLDEN_INDEX_VALUE_HEX)
        );
    }

    #[test]
    fn encodes_access_token_keys_and_values_byte_for_byte_like_java() {
        assert_eq!(
            jdk::encode_string(&access_token_key(GOLDEN_TOKEN)),
            from_hex(GOLDEN_TOKEN_KEY_HEX)
        );
        assert_eq!(
            jdk::encode_access_token(&golden_access_token()),
            from_hex(GOLDEN_ACCESS_TOKEN_HEX)
        );
    }

    #[test]
    fn decodes_java_serialized_access_token_and_index() {
        assert_eq!(
            jdk::decode_string(&from_hex(GOLDEN_INDEX_VALUE_HEX)).unwrap(),
            GOLDEN_TOKEN
        );
        assert_eq!(
            jdk::decode_string(&from_hex(GOLDEN_INDEX_KEY_HEX)).unwrap(),
            "brainid:openapi:index:rt_openapi_e2e_client"
        );
        assert_eq!(
            jdk::decode_access_token(&from_hex(GOLDEN_ACCESS_TOKEN_HEX)).unwrap(),
            golden_access_token()
        );
    }

    #[test]
    fn round_trips_modified_utf8_strings() {
        let value = "客户端-\u{1F600}";
        assert_eq!(
            jdk::decode_string(&jdk::encode_string(value)).unwrap(),
            value
        );
        let token = AccessToken::new(value, format!("{value}-token"), 60);
        assert_eq!(
            jdk::decode_access_token(&jdk::encode_access_token(&token)).unwrap(),
            token
        );
    }

    #[test]
    fn rejects_malformed_java_serialization() {
        assert!(jdk::decode_string(b"{}").is_err());
        assert!(jdk::decode_string(&from_hex(GOLDEN_ACCESS_TOKEN_HEX)).is_err());
        assert!(jdk::decode_access_token(&from_hex(GOLDEN_INDEX_VALUE_HEX)).is_err());
        let mut truncated = from_hex(GOLDEN_ACCESS_TOKEN_HEX);
        truncated.pop();
        assert!(jdk::decode_access_token(&truncated).is_err());
    }
}
