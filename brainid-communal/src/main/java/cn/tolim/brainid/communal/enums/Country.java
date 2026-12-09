package cn.tolim.brainid.communal.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Country implements BaseEnum {
  AD("AD", "Andorra"),

  AT("AT", "Austria"),

  AU("AU", "Australia"),

  AL("AL", "Albania"),

  DZ("DZ", "Algeria"),

  IE("IE", "Ireland"),

  AF("AF", "Afghanistan"),

  AI("AI", "Anguilla"),

  AO("AO", "Angola"),

  AR("AR", "Argentina"),

  EG("EG", "Egypt"),

  AW("AW", "Aruba"),

  AE("AE", "United Arab Emirates"),

  OM("OM", "Oman"),

  AZ("AZ", "Azerbaijan"),

  ET("ET", "Ethiopia"),

  EE("EE", "Estonia"),

  AG("AG", "Antigua and Barbuda"),

  BB("BB", "Barbados"),

  PG("PG", "Papua New Guinea"),

  BW("BW", "Botswana"),

  IS("IS", "Iceland"),

  BT("BT", "Bhutan"),

  PR("PR", "Puerto Rico"),

  BY("BY", "Belarus"),

  BS("BS", "Bahamas"),

  BG("BG", "Bulgaria"),

  BF("BF", "Burkina Faso"),

  PK("PK", "Pakistan"),

  PL("PL", "Poland"),

  BH("BH", "Bahrain"),

  BI("BI", "Burundi"),

  PY("PY", "Paraguay"),

  BE("BE", "Belgium"),

  PS("PS", "Palestine, State of"),

  BO("BO", "Bolivia, Plurinational State of"),

  BZ("BZ", "Belize"),

  BM("BM", "Bermuda"),

  MP("MP", "Northern Mariana Islands"),

  BJ("BJ", "Benin"),

  PA("PA", "Panama"),

  BA("BA", "Bosnia and Herzegovina"),

  BV("BV", "Bouvet Island"),

  BR("BR", "Brazil"),

  GQ("GQ", "Equatorial Guinea"),

  KP("KP", "Korea, Democratic People's Republic of"),

  TL("TL", "Timor-Leste"),

  DE("DE", "Germany"),

  TG("TG", "Togo"),

  VA("VA", "Holy See (Vatican City State)"),

  DK("DK", "Denmark"),

  DM("DM", "Dominica"),

  DO("DO", "Dominican Republic"),

  EC("EC", "Ecuador"),

  RU("RU", "Russian Federation"),

  ER("ER", "Eritrea"),

  CV("CV", "Cape Verde"),

  FR("FR", "France"),

  FI("FI", "Finland"),

  PH("PH", "Philippines"),

  FK("FK", "Falkland Islands (Malvinas)"),

  FO("FO", "Faroe Islands"),

  PF("PF", "French Polynesia"),

  GF("GF", "French Guiana"),

  TF("TF", "French Southern Territories"),

  CU("CU", "Cuba"),

  GM("GM", "Gambia"),

  GU("GU", "Guam"),

  GP("GP", "Guadeloupe"),

  CG("CG", "Congo"),

  CD("CD", "Congo, the Democratic Republic of the"),

  CO("CO", "Colombia"),

  GE("GE", "Georgia"),

  GL("GL", "Greenland"),

  GD("GD", "Grenada"),

  CR("CR", "Costa Rica"),

  GG("GG", "Guernsey"),

  GY("GY", "Guyana"),

  HT("HT", "Haiti"),

  HM("HM", "Heard Island and McDonald Islands"),

  HN("HN", "Honduras"),

  KR("KR", "Korea, Republic of"),

  NL("NL", "Netherlands"),

  ME("ME", "Montenegro"),

  KZ("KZ", "Kazakhstan"),

  FJ("FJ", "Fiji"),

  ZW("ZW", "Zimbabwe"),

  DJ("DJ", "Djibouti"),

  KG("KG", "Kyrgyzstan"),

  CZ("CZ", "Czech Republic"),

  KI("KI", "Kiribati"),

  GH("GH", "Ghana"),

  CA("CA", "Canada"),

  GN("GN", "Guinea"),

  GW("GW", "Guinea-Bissau"),

  GA("GA", "Gabon"),

  KH("KH", "Cambodia"),

  CK("CK", "Cook Islands"),

  CC("CC", "Cocos (Keeling) Islands"),

  HR("HR", "Croatia"),

  KM("KM", "Comoros"),

  CM("CM", "Cameroon"),

  KY("KY", "Cayman Islands"),

  KE("KE", "Kenya"),

  QA("QA", "Qatar"),

  KW("KW", "Kuwait"),

  NR("NR", "Nauru"),

  LR("LR", "Liberia"),

  LB("LB", "Lebanon"),

  LY("LY", "Libya"),

  RO("RO", "Romania"),

  LU("LU", "Luxembourg"),

  LS("LS", "Lesotho"),

  LT("LT", "Lithuania"),

  LV("LV", "Latvia"),

  LA("LA", "Lao People's Democratic Republic"),

  RW("RW", "Rwanda"),

  LI("LI", "Liechtenstein"),

  MM("MM", "Myanmar"),

  MG("MG", "Madagascar"),

  IM("IM", "Isle of Man"),

  MV("MV", "Maldives"),

  MD("MD", "Moldova, Republic of"),

  MT("MT", "Malta"),

  US("US", "United States"),

  MN("MN", "Mongolia"),

  BD("BD", "Bangladesh"),

  FM("FM", "Micronesia, Federated States of"),

  PE("PE", "Peru"),

  ML("ML", "Mali"),

  MA("MA", "Morocco"),

  MU("MU", "Mauritius"),

  MR("MR", "Mauritania"),

  MW("MW", "Malawi"),

  MY("MY", "Malaysia"),

  MC("MC", "Monaco"),

  MK("MK", "Macedonia, the Former Yugoslav Republic of"),

  MZ("MZ", "Mozambique"),

  MH("MH", "Marshall Islands"),

  AS("AS", "American Samoa"),

  MQ("MQ", "Martinique"),

  MS("MS", "Montserrat"),

  MX("MX", "Mexico"),

  YT("YT", "Mayotte"),

  NU("NU", "Niue"),

  NP("NP", "Nepal"),

  ZA("ZA", "South Africa"),

  NF("NF", "Norfolk Island"),

  NI("NI", "Nicaragua"),

  NA("NA", "Namibia"),

  GS("GS", "South Georgia and the South Sandwich Islands"),

  NE("NE", "Niger"),

  NG("NG", "Nigeria"),

  SS("SS", "South Sudan"),

  NO("NO", "Norway"),

  PW("PW", "Palau"),

  PN("PN", "Pitcairn"),

  PT("PT", "Portugal"),

  JP("JP", "Japan"),

  SE("SE", "Sweden"),

  CH("CH", "Switzerland"),

  SD("SD", "Sudan"),

  CX("CX", "Christmas Island"),

  ST("ST", "Sao Tome and Principe"),

  SV("SV", "El Salvador"),

  RS("RS", "Serbia"),

  SH("SH", "Saint Helena, Ascension and Tristan da Cunha"),

  KN("KN", "Saint Kitts and Nevis"),

  SK("SK", "Slovakia"),

  SL("SL", "Sierra Leone"),

  LK("LK", "Sri Lanka"),

  SB("SB", "Solomon Islands"),

  SR("SR", "Suriname"),

  SI("SI", "Slovenia"),

  LC("LC", "Saint Lucia"),

  SO("SO", "Somalia"),

  SM("SM", "San Marino"),

  WS("WS", "Samoa"),

  SN("SN", "Senegal"),

  PM("PM", "Saint Pierre and Miquelon"),

  CY("CY", "Cyprus"),

  SC("SC", "Seychelles"),

  SA("SA", "Saudi Arabia"),

  SJ("SJ", "Svalbard and Jan Mayen"),

  SZ("SZ", "Swaziland"),

  VC("VC", "Saint Vincent and the Grenadines"),

  TR("TR", "Turkey"),

  TH("TH", "Thailand"),

  TO("TO", "Tonga"),

  TJ("TJ", "Tajikistan"),

  TK("TK", "Tokelau"),

  TM("TM", "Turkmenistan"),

  TC("TC", "Turks and Caicos Islands"),

  TT("TT", "Trinidad and Tobago"),

  TN("TN", "Tunisia"),

  TZ("TZ", "Tanzania, United Republic of"),

  TV("TV", "Tuvalu"),

  GT("GT", "Guatemala"),

  VG("VG", "Virgin Islands, British"),

  VI("VI", "Virgin Islands, U.S."),

  UG("UG", "Uganda"),

  UA("UA", "Ukraine"),

  BN("BN", "Brunei Darussalam"),

  UY("UY", "Uruguay"),

  WF("WF", "Wallis and Futuna"),

  VU("VU", "Vanuatu"),

  VE("VE", "Venezuela, Bolivarian Republic of"),

  UZ("UZ", "Uzbekistan"),

  ES("ES", "Spain"),

  SG("SG", "Singapore"),

  NC("NC", "New Caledonia"),

  GR("GR", "Greece"),

  SY("SY", "Syrian Arab Republic"),

  EH("EH", "Western Sahara"),

  NZ("NZ", "New Zealand"),

  HU("HU", "Hungary"),

  JO("JO", "Jordan"),

  IN("IN", "India"),

  IT("IT", "Italy"),

  ID("ID", "Indonesia"),

  GB("GB", "United Kingdom"),

  IR("IR", "Iran, Islamic Republic of"),

  IQ("IQ", "Iraq"),

  YE("YE", "Yemen"),

  JM("JM", "Jamaica"),

  AM("AM", "Armenia"),

  VN("VN", "Viet Nam"),

  IL("IL", "Israel"),

  IO("IO", "British Indian Ocean Territory"),

  GI("GI", "Gibraltar"),

  ZM("ZM", "Zambia"),

  TD("TD", "Chad"),

  CF("CF", "Central African Republic"),

  CN("CN", "China"),

  MO("MO", "Macao"),

  TW("TW", "Taiwan, Province of China"),

  HK("HK", "Hong Kong"),

  CL("CL", "Chile"),

  JE("JE", "Jersey"),

  BQ("BQ", "Bonaire, Sint Eustatius and Saba"),

  UM("UM", "United States Minor Outlying Islands (the)"),

  CI("CI", "Côte d'Ivoire");

  @JsonValue private final String code;
  private final String name;

  Country(String code, String name) {
    this.code = code;
    this.name = name;
  }

  @EnumConvert
  public static Country getCountry(String code) {
    Country[] values = values();
    for (Country country : values) {
      if (String.valueOf(country.getCode()).equals(code)) {
        return country;
      }
    }
    return null;
  }

  public static Country getByCountryName(String name) {
    Country[] values = values();
    for (Country country : values) {
      if (String.valueOf(country.getName()).equals(name)) {
        return country;
      }
    }
    return null;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return name;
  }

  public String getName() {
    return name;
  }
}
