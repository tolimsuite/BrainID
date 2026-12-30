export interface SessionGeoLocation {
  ip?: string;
  countryName?: string;
  provinceName?: string;
  cityName?: string;
}

export interface SessionUserAgent {
  browser?: string;
  browserMajorVersion?: string;
  deviceType?: string;
  platform?: string;
  platformVersion?: string;
}

export interface SessionList {
  id: string;
  userId?: string;
  username: string;
  userType?: string;
  appCode?: string;
  loginType?: string;
  deviceId?: string;
  authType?: string;
  geoLocation?: SessionGeoLocation;
  userAgent?: SessionUserAgent;
  loginTime: string;
  lastRequest: string;
  sessionId: string;
}
