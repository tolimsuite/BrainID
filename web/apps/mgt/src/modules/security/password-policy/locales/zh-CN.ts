export default {
  'pages.setting.security.password_policy': '密码策略',
  'pages.setting.security.password_policy.rule.0.message':
    '配置密码相关策略。保存后，所有密码新增或变更均会进行校验。',
  'pages.setting.security.password_policy.password_length_limit': '密码长度限制',
  'pages.setting.security.password_policy.password_least_length': '最小长度',
  'pages.setting.security.password_policy.password_biggest_length': '最大长度',
  'pages.setting.security.password_policy.password_length_range_invalid':
    '最小长度不能大于最大长度',
  'pages.setting.security.password_policy.password_complexity': '密码复杂度',
  'pages.setting.security.password_policy.0': '任意密码',
  'pages.setting.security.password_policy.1': '必须包含数字和字母',
  'pages.setting.security.password_policy.2': '必须包含数字和大写字母',
  'pages.setting.security.password_policy.3': '必须包含数字、大写字母、小写字母、和特殊字符',
  'pages.setting.security.password_policy.4': '至少包含数字、字母、和特殊字符中的两种',
  'pages.setting.security.password_policy.5':
    '至少包含数字、大写字母、小写字母、和特殊字符中的三种',
  'pages.setting.security.password_policy.password_expiration_check': '密码过期检查',
  'pages.setting.security.password_policy.password_expiration_check.tooltip':
    '开启后，系统会计算密码设置时间',
  'pages.setting.security.password_policy.password_expiration_check.expiration-date': '有效期',
  'pages.setting.security.password_policy.password_expiration_check.day': '天',
  'pages.setting.security.password_policy.before_expiration': '过期前',
  'pages.setting.security.password_policy.before_expiration.day': '天提醒',
  'pages.setting.security.password_policy.password_same_characters': '密码相同字符',
  'pages.setting.security.password_policy.password_same_characters.tooltip':
    '密码不能连续存在相同字符个数',
  'pages.setting.security.password_policy.user_info_check': '用户信息检查',
  'pages.setting.security.password_policy.user_info_check.tooltip':
    '开启后，密码中将不能包含用户名、手机号、邮箱前缀和姓名拼音',
  'pages.setting.security.password_policy.hist_password_check': '历史密码检查',
  'pages.setting.security.password_policy.hist_password_check.tooltip':
    '检查设置的密码是否为历史密码。',
  'pages.setting.security.password_policy.range_password_history': '历史密码次数范围',
  'pages.setting.security.password_policy.range_password_history.tooltip':
    '检查历史密码次数范围，该值必须介于1到10次密码之间。',
  'pages.setting.security.password_policy.illegal-character-sequences': '非法字符序列',
  'pages.setting.security.password_policy.illegal_character_sequences.tooltip':
    '防止非法字符序列，例如键盘、字母、数字。',
  'pages.setting.security.password_policy.weak_password_checking': '弱密码检查',
  'pages.setting.security.password_policy.weak_password_checking.tooltip':
    '弱密码通常是指容易被别人猜测到或被破解工具破解的密码。在设置或修改密码时，如果密码是弱密码字典中的密码，则系统会强制用户重新设置，以提升用户密码的安全性。',
  'pages.setting.security.password_policy.weak_password_checking.password_library': '内置弱密码库',
  'pages.setting.security.password_policy.other_weak_passwords': '其他弱密码',
  'pages.setting.security.password_policy.other_weak_passwords.extra': '每行代表一条弱密码',
  'pages.setting.security.password_policy.tabs.global': '全局默认策略',
  'pages.setting.security.password_policy.tabs.fine_grained': '细粒度策略',
  'pages.setting.security.password_policy.fine_grained.create': '新建策略',
  'pages.setting.security.password_policy.fine_grained.search.name.placeholder':
    '按策略名称搜索',
  'pages.setting.security.password_policy.fine_grained.columns.name': '策略名称',
  'pages.setting.security.password_policy.fine_grained.columns.description': '描述',
  'pages.setting.security.password_policy.fine_grained.columns.priority': '优先级',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope': '用户范围',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope.all_users':
    '所有用户',
  'pages.setting.security.password_policy.fine_grained.columns.user_scope.custom':
    '自定义 {count} 项',
  'pages.setting.security.password_policy.fine_grained.columns.enabled': '状态',
  'pages.setting.security.password_policy.fine_grained.columns.enabled.yes': '已启用',
  'pages.setting.security.password_policy.fine_grained.columns.enabled.no': '已停用',
  'pages.setting.security.password_policy.fine_grained.columns.update_time': '更新时间',
  'pages.setting.security.password_policy.fine_grained.columns.actions': '操作',
  'pages.setting.security.password_policy.fine_grained.actions.edit': '编辑',
  'pages.setting.security.password_policy.fine_grained.actions.enable': '启用',
  'pages.setting.security.password_policy.fine_grained.actions.disable': '停用',
  'pages.setting.security.password_policy.fine_grained.actions.delete': '删除',
  'pages.setting.security.password_policy.fine_grained.actions.move_up': '上移',
  'pages.setting.security.password_policy.fine_grained.actions.move_down': '下移',
  'pages.setting.security.password_policy.fine_grained.actions.delete_title':
    '删除密码策略',
  'pages.setting.security.password_policy.fine_grained.actions.delete_confirm':
    '确定删除策略“{name}”吗？此操作无法撤销。',
  'pages.setting.security.password_policy.fine_grained.actions.delete_success':
    '策略已删除',
  'pages.setting.security.password_policy.fine_grained.actions.status_success':
    '策略状态已更新',
  'pages.setting.security.password_policy.fine_grained.actions.sort_success':
    '策略顺序已更新',
  'pages.setting.security.password_policy.fine_grained.actions.save_failed':
    '操作失败',
  'pages.setting.security.password_policy.form.title.create': '新建密码策略',
  'pages.setting.security.password_policy.form.title.edit': '编辑密码策略',
  'pages.setting.security.password_policy.form.back': '返回策略列表',
  'pages.setting.security.password_policy.form.name': '策略名称',
  'pages.setting.security.password_policy.form.name.placeholder': '请输入策略名称',
  'pages.setting.security.password_policy.form.name.required': '请输入策略名称',
  'pages.setting.security.password_policy.form.name.too_long': '策略名称不能超过 128 个字符',
  'pages.setting.security.password_policy.form.description': '描述',
  'pages.setting.security.password_policy.form.description.placeholder': '可选，说明策略的用途',
  'pages.setting.security.password_policy.form.priority': '优先级',
  'pages.setting.security.password_policy.form.priority.tooltip':
    '数值越小越先匹配，按优先级顺序执行。',
  'pages.setting.security.password_policy.form.priority.required': '请输入优先级',
  'pages.setting.security.password_policy.form.user_scope': '用户范围',
  'pages.setting.security.password_policy.form.user_scope.required': '请选择用户范围',
  'pages.setting.security.password_policy.form.user_scope.help':
    '选择“所有用户”时，策略对除排除用户外的所有用户生效；选择“自定义”时，用户满足任意一个条件即可命中。',
  'pages.setting.security.password_policy.form.user_scope.all_users': '所有用户',
  'pages.setting.security.password_policy.form.user_scope.custom': '自定义',
  'pages.setting.security.password_policy.form.subject_type': '条件类型',
  'pages.setting.security.password_policy.form.subject_type.required': '请选择条件类型',
  'pages.setting.security.password_policy.form.subject_type.user': '用户',
  'pages.setting.security.password_policy.form.subject_type.user_group': '用户组',
  'pages.setting.security.password_policy.form.subject_type.organization': '组织机构',
  'pages.setting.security.password_policy.form.subject_type.position': '岗位',
  'pages.setting.security.password_policy.form.subject_ids.placeholder': '请选择用户',
  'pages.setting.security.password_policy.form.subject_ids.user_group.placeholder':
    '请选择用户组',
  'pages.setting.security.password_policy.form.subject_ids.organization.placeholder':
    '请选择组织机构',
  'pages.setting.security.password_policy.form.subject_ids.position.placeholder':
    '请选择岗位',
  'pages.setting.security.password_policy.form.subject_ids.required': '请选择范围对象',
  'pages.setting.security.password_policy.form.add_subject': '添加用户范围',
  'pages.setting.security.password_policy.form.remove_subject': '删除条件',
  'pages.setting.security.password_policy.form.custom_scope.required':
    '自定义用户范围至少需要一个条件',
  'pages.setting.security.password_policy.form.excluded_users': '排除用户',
  'pages.setting.security.password_policy.form.excluded_users.placeholder':
    '请输入用户名搜索用户',
  'pages.setting.security.password_policy.form.excluded_users.help':
    '排除的用户不应用此策略。',
  'pages.setting.security.password_policy.form.cancel': '取消',
  'pages.setting.security.password_policy.form.submit': '保存策略',
  'pages.setting.security.password_policy.form.save_success': '密码策略已保存',
  'pages.setting.security.password_policy.form.save_failed': '密码策略保存失败'
};
