
use reqwest::Client;
use serde_json::Value;
use std::env;

const BASE_URL: &str = "https://ummahapi.com/api";

pub struct QuranApi {
    client: Client,
    api_key: Option<String>,
}

impl QuranApi {
    pub fn new() -> Result<Self, String> {
        let api_key = env::var("UMMAH_API_KEY")
            .ok()
            .filter(|key| !key.trim().is_empty());

        let client = Client::builder()
            .build()
            .map_err(|e| format!("HTTP client error: {e}"))?;

        Ok(Self { client, api_key })
    }

    pub async fn get_surah(
        &self,
        surah_number: u8,
    ) -> Result<Value, String> {
        if !(1..=114).contains(&surah_number) {
            return Err("Invalid Surah number".to_string());
        }

        let url = format!(
            "{}/quran/surah/{}",
            BASE_URL,
            surah_number
        );

        let mut request = self.client.get(url);

        if let Some(key) = &self.api_key {
            request = request.header("X-API-Key", key);
        }

        let response = request
            .send()
            .await
            .map_err(|e| format!("Request failed: {e}"))?;

        let status = response.status();

        if !status.is_success() {
            let body = response.text().await.unwrap_or_default();
            return Err(format!("UmmahAPI error ({status}): {body}"));
        }

        response
            .json::<Value>()
            .await
            .map_err(|e| format!("Invalid JSON response: {e}"))
    }
}
