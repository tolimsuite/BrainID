export enum UserType {
  admin = 'admin',
  user = 'user'
}

export enum EventStatus {
  success = 'success',
  fail = 'fail'
}

export interface AuditTarget {
  id?: string;
  name?: string;
  type?: string;
  typeName?: string;
}

export interface AuditGeoLocation {
  ip?: string;
  countryName?: string;
  provinceName?: string;
  cityName?: string;
}

export interface AuditUserAgent {
  platform?: string;
  browser?: string;
  deviceType?: string;
}

export interface AuditList {
  id: string;
  username?: string;
  context?: string;
  targets?: AuditTarget[];
  userId?: string;
  userAgent?: AuditUserAgent;
  geoLocation?: AuditGeoLocation;
  eventType: string;
  userType: 'admin' | 'user';
  eventResult?: string;
  eventTime: string;
  eventStatus: 'success' | 'fail';
}

export interface AuditType {
  name: string;
  code: string;
}

export interface AuditTypeGroup {
  name: string;
  code: string;
  types?: AuditType[];
}
