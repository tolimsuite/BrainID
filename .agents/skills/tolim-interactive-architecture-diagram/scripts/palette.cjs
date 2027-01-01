// Structured color decisions only. No guessing colors from request keywords.
const COLOR_NAMES={"红":"#C00000","正红":"#C00000","蓝":"#1F6FB4","科技蓝":"#1F6FB4","绿":"#2E7D32","橙":"#E65100","暖橙":"#E65100","紫":"#6A1B9A","金":"#B8860B","黑":"#000000","白":"#FFFFFF",red:"#C00000",blue:"#1F6FB4",green:"#2E7D32",orange:"#E65100",purple:"#6A1B9A",gold:"#B8860B",black:"#000000",white:"#FFFFFF"};
const PRESETS=['corporate_red','corporate_blue','tech_blue','red-gold-compact-v1','blue-compact-v1'];
const failure=(code,message)=>({status:'error',error:{code,message,recoverable:true}});
function validateBasePalette(raw){
 let value;try{value=typeof raw==='string'?JSON.parse(raw):raw;}catch(e){return {error:failure('INVALID_BASE_PALETTE','base_palette must be valid JSON')};}
 const fail=m=>({error:failure('INVALID_BASE_PALETTE',m)});
 if(!value||typeof value!=='object'||Array.isArray(value)||!Object.keys(value).length)return fail('base_palette must be a non-empty object');
 const rich=Object.hasOwn(value,'version');const allowed=rich?['version','primary','secondary','background']:['primary','style_preset'];
 if(Object.keys(value).some(k=>!allowed.includes(k)))return fail('base_palette contains unknown or conflicting fields; secondary colors and backgrounds require version:1');
 if(rich&&value.version!==1)return fail('unsupported base_palette.version');
 const result=rich?{version:1}:{};
 for(const key of ['primary','secondary','background'])if(value[key]!=null){
  if(typeof value[key]!=='string')return fail(`${key} must be a color string`);
  const color=value[key].trim();const named=Object.hasOwn(COLOR_NAMES,color.toLowerCase())?COLOR_NAMES[color.toLowerCase()]:null;
  if(/^#[0-9a-fA-F]{6}$/.test(color))result[key]=color.toUpperCase();else if(named)result[key]=named;else return fail(`${key} must be a 6-digit hex color or a supported color name`);
 }
 if(rich&&!result.primary)return fail('version:1 requires primary');
 if(value.style_preset!=null){if(!PRESETS.includes(value.style_preset))return fail('unsupported style_preset');result.style_preset=value.style_preset;}
 if(result.primary&&result.style_preset?.endsWith('-v1'))return fail('versioned visual presets own their colors; omit primary');
 if(!Object.keys(result).length)return fail('primary or style_preset is required');
 return {value:result};
}
function choosePalette(palette,useDefault,existing){
 if(typeof useDefault!=='boolean')return {error:failure('PALETTE_CONFLICT','useDefaultPalette must be a boolean')};
 if(useDefault&&(palette||existing))return {error:failure('PALETTE_CONFLICT','the default choice cannot be combined with a selected palette or inheritance from an existing diagram')};
 if(palette)return {choice:'selected'};
 if(existing)return {choice:'inherit'};
 if(useDefault)return {choice:'default'};
 return {error:failure('PALETTE_SELECTION_REQUIRED','pass the palette selection in base_palette first; when the user does not specify a palette, explicitly use --use_default_palette; existing diagrams inherit the session_id palette')};
}
function validatePaletteCapability(caps,palette,route){
 if(!palette?.version)return null;
 const supported=caps?.co_design?.palette;
 if(route!=='co_design'||!supported?.versions?.includes(palette.version)||!supported.routes?.includes(route)||Object.keys(palette).some(k=>!supported.fields?.includes(k)))return failure('PALETTE_UNSUPPORTED','this entry point or backend does not declare the palette protocol capabilities in use; cannot drop the secondary color/background or fall back to the default palette');
 return null;
}
module.exports={validateBasePalette,choosePalette,validatePaletteCapability,COLOR_NAME_MAP:COLOR_NAMES,STYLE_PRESET_ENUM:PRESETS};
