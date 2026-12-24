import {defineMessages, defineResources} from '@stellar-enclosure/stellar-enclosure-web-shared/permissions'

export const applicationPageCode = 'app.web'
const homeTitle = '资源目录'

export const homeResource = {
  key: 'app.page.home',
  type: 'PAGE',
  target: {route: '/home', label: homeTitle, order: '1'},
  access: 'PUBLIC',
  i18n: {pageCode: applicationPageCode, labelKey: 'home.title'},
} as const

export const applicationResources = defineResources([
  {
    key: 'app.app.main',
    type: 'APP',
    target: {applicationCode: 'stellar-enclosure-source-react-admin'},
    access: 'PUBLIC',
    i18n: {pageCode: applicationPageCode, labelKey: 'app.title'},
  },
  homeResource,
] as const)

export const applicationMessages = defineMessages([
  {pageCode: applicationPageCode, key: 'app.title', defaultLocale: 'zh-CN', defaults: {'zh-CN': 'Stellar Enclosure', 'en-US': 'Stellar Enclosure'}},
  {pageCode: applicationPageCode, key: 'home.title', defaultLocale: 'zh-CN', defaults: {'zh-CN': homeTitle, 'en-US': 'Resource Directory'}},
  {pageCode: applicationPageCode, key: 'home.searchKeyword', defaultLocale: 'zh-CN', defaults: {'zh-CN': '关键字', 'en-US': 'Keyword'}},
  {pageCode: applicationPageCode, key: 'home.searchKeywordPlaceholder', defaultLocale: 'zh-CN', defaults: {'zh-CN': '输入编码或名称', 'en-US': 'Enter code or name'}},
  {pageCode: applicationPageCode, key: 'home.statusFilter', defaultLocale: 'zh-CN', defaults: {'zh-CN': '状态', 'en-US': 'Status'}},
  {pageCode: applicationPageCode, key: 'home.statusActive', defaultLocale: 'zh-CN', defaults: {'zh-CN': '启用', 'en-US': 'Active'}},
  {pageCode: applicationPageCode, key: 'home.statusDisabled', defaultLocale: 'zh-CN', defaults: {'zh-CN': '停用', 'en-US': 'Disabled'}},
  {pageCode: applicationPageCode, key: 'home.columnCode', defaultLocale: 'zh-CN', defaults: {'zh-CN': '资源编码', 'en-US': 'Resource Code'}},
  {pageCode: applicationPageCode, key: 'home.columnName', defaultLocale: 'zh-CN', defaults: {'zh-CN': '资源名称', 'en-US': 'Resource Name'}},
  {pageCode: applicationPageCode, key: 'home.columnStatus', defaultLocale: 'zh-CN', defaults: {'zh-CN': '状态', 'en-US': 'Status'}},
  {pageCode: applicationPageCode, key: 'home.columnUpdatedAt', defaultLocale: 'zh-CN', defaults: {'zh-CN': '更新时间 (UTC)', 'en-US': 'Updated At (UTC)'}},
  {pageCode: applicationPageCode, key: 'home.empty', defaultLocale: 'zh-CN', defaults: {'zh-CN': '暂无资源记录', 'en-US': 'No resource records'}},
  {pageCode: applicationPageCode, key: 'login.initializing', defaultLocale: 'zh-CN', defaults: {'zh-CN': '初始化登录', 'en-US': 'Initializing sign-in'}},
  {pageCode: applicationPageCode, key: 'login.configurationInvalid', defaultLocale: 'zh-CN', defaults: {'zh-CN': '应用登录配置无效', 'en-US': 'Invalid application sign-in configuration'}},
  {pageCode: applicationPageCode, key: 'login.required', defaultLocale: 'zh-CN', defaults: {'zh-CN': '请登录', 'en-US': 'Please sign in'}},
  {pageCode: applicationPageCode, key: 'login.requiredAgain', defaultLocale: 'zh-CN', defaults: {'zh-CN': '请重新登录', 'en-US': 'Please sign in again'}},
  {pageCode: applicationPageCode, key: 'login.standalone', defaultLocale: 'zh-CN', defaults: {'zh-CN': '打开应用登录', 'en-US': 'Open the application to sign in'}},
  {pageCode: applicationPageCode, key: 'login.action', defaultLocale: 'zh-CN', defaults: {'zh-CN': '登录', 'en-US': 'Sign in'}},
  {pageCode: applicationPageCode, key: 'login.singleSignOn', defaultLocale: 'zh-CN', defaults: {'zh-CN': '统一身份登录', 'en-US': 'Sign in with single sign-on'}},
  {pageCode: applicationPageCode, key: 'login.incomplete', defaultLocale: 'zh-CN', defaults: {'zh-CN': '登录未完成', 'en-US': 'Sign-in was not completed'}},
  {pageCode: applicationPageCode, key: 'login.retry', defaultLocale: 'zh-CN', defaults: {'zh-CN': '登录未完成，请重试', 'en-US': 'Sign-in was not completed. Please try again.'}},
  {pageCode: applicationPageCode, key: 'login.returnToApp', defaultLocale: 'zh-CN', defaults: {'zh-CN': '返回应用', 'en-US': 'Return to the application'}},
  {pageCode: applicationPageCode, key: 'login.popupComplete', defaultLocale: 'zh-CN', defaults: {'zh-CN': '已返回授权结果，请关闭此窗口', 'en-US': 'Authorization was returned. You can close this window.'}},
  {pageCode: applicationPageCode, key: 'logout.action', defaultLocale: 'zh-CN', defaults: {'zh-CN': '退出登录', 'en-US': 'Sign out'}},
  {pageCode: applicationPageCode, key: 'logout.failed', defaultLocale: 'zh-CN', defaults: {'zh-CN': '退出登录失败', 'en-US': 'Sign-out failed'}},
  {pageCode: applicationPageCode, key: 'authorization.loading', defaultLocale: 'zh-CN', defaults: {'zh-CN': '加载当前身份与权限范围', 'en-US': 'Loading the current identity and permissions'}},
  {pageCode: applicationPageCode, key: 'authorization.loadingPermissions', defaultLocale: 'zh-CN', defaults: {'zh-CN': '加载权限', 'en-US': 'Loading permissions'}},
  {pageCode: applicationPageCode, key: 'authorization.scopeMismatch', defaultLocale: 'zh-CN', defaults: {'zh-CN': '权限快照与当前身份或部署范围不一致', 'en-US': 'Permissions do not match the current identity or deployment'}},
  {pageCode: applicationPageCode, key: 'authorization.forbidden', defaultLocale: 'zh-CN', defaults: {'zh-CN': '当前身份无权访问', 'en-US': 'Your current identity does not have access'}},
  {pageCode: applicationPageCode, key: 'authorization.unavailable', defaultLocale: 'zh-CN', defaults: {'zh-CN': '授权服务暂不可用', 'en-US': 'The authorization service is unavailable'}},
  {pageCode: applicationPageCode, key: 'authorization.invalidState', defaultLocale: 'zh-CN', defaults: {'zh-CN': '授权状态不可用', 'en-US': 'The authorization state is unavailable'}},
  {pageCode: applicationPageCode, key: 'authorization.fieldsUnavailable', defaultLocale: 'zh-CN', defaults: {'zh-CN': '字段权限暂不可用，相关字段已隐藏或禁用', 'en-US': 'Field permissions are unavailable. The affected fields are hidden or disabled.'}},
  {pageCode: applicationPageCode, key: 'authorization.routeForbidden', defaultLocale: 'zh-CN', defaults: {'zh-CN': '无权访问此页面', 'en-US': 'You do not have access to this page'}},
  {pageCode: applicationPageCode, key: 'authorization.noAccessibleRoute', defaultLocale: 'zh-CN', defaults: {'zh-CN': '没有可访问页面', 'en-US': 'No accessible pages'}},
  {pageCode: applicationPageCode, key: 'role.title', defaultLocale: 'zh-CN', defaults: {'zh-CN': '激活角色', 'en-US': 'Activate roles'}},
  {pageCode: applicationPageCode, key: 'role.instructions', defaultLocale: 'zh-CN', defaults: {'zh-CN': '选择需要激活的角色后提交完整角色集合。', 'en-US': 'Select the roles to activate and submit the complete selection.'}},
  {pageCode: applicationPageCode, key: 'role.configurationError', defaultLocale: 'zh-CN', defaults: {'zh-CN': '角色配置存在错误', 'en-US': 'The role configuration contains errors'}},
  {pageCode: applicationPageCode, key: 'role.conflict', defaultLocale: 'zh-CN', defaults: {'zh-CN': '所选角色在同一应用内互斥', 'en-US': 'The selected roles conflict within the same application'}},
  {pageCode: applicationPageCode, key: 'role.submit', defaultLocale: 'zh-CN', defaults: {'zh-CN': '激活所选角色', 'en-US': 'Activate selected roles'}},
  {pageCode: applicationPageCode, key: 'role.activationFailed', defaultLocale: 'zh-CN', defaults: {'zh-CN': '角色激活失败', 'en-US': 'Role activation failed'}},
  {pageCode: applicationPageCode, key: 'role.reauthentication', defaultLocale: 'zh-CN', defaults: {'zh-CN': '重新认证', 'en-US': 'Reauthenticate'}},
  {pageCode: applicationPageCode, key: 'role.reauthenticateStandalone', defaultLocale: 'zh-CN', defaults: {'zh-CN': '打开应用重新认证', 'en-US': 'Open the application to reauthenticate'}},
  {pageCode: applicationPageCode, key: 'role.reauthenticationFailed', defaultLocale: 'zh-CN', defaults: {'zh-CN': '重新认证未完成，请重试', 'en-US': 'Reauthentication was not completed. Please try again.'}},
  {pageCode: applicationPageCode, key: 'action.reload', defaultLocale: 'zh-CN', defaults: {'zh-CN': '重新加载', 'en-US': 'Reload'}},
  {pageCode: applicationPageCode, key: 'action.retry', defaultLocale: 'zh-CN', defaults: {'zh-CN': '重试', 'en-US': 'Retry'}},
] as const)
