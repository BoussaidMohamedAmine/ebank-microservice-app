<#import "template.ftl" as layout>
<#-- Formulaire de connexion : il envoie l'identifiant et le mot de passe à Keycloak, jamais à Angular -->
<#assign hasError = messagesPerField.existsError('username','password')>
<@layout.registrationLayout displayMessage=!hasError; section>
  <#if section = "header">
    ${msg("loginAccountTitle")}
  <#elseif section = "form">
    <form id="kc-form-login" action="${url.loginAction}" method="post" onsubmit="document.getElementById('kc-login').disabled = true;">
      <#if hasError>
        <div id="input-error" class="${properties.kcAlertClass} alert-error" role="alert">
          ${kcSanitize(messagesPerField.getFirstError('username','password'))?no_esc}
        </div>
      </#if>

      <#if !usernameHidden??>
        <div class="${properties.kcFormGroupClass}">
          <label for="username" class="${properties.kcLabelClass}">${msg("username")}</label>
          <div class="${properties.kcInputGroup}">
            <span class="icon icon-person"></span>
            <input id="username" name="username" type="text" class="${properties.kcInputClass}" value="${(login.username!'')}"
                   autocomplete="username" autocapitalize="none" spellcheck="false" required autofocus
                   <#if hasError>aria-invalid="true" aria-describedby="input-error"</#if>>
          </div>
        </div>
      </#if>

      <div class="${properties.kcFormGroupClass}">
        <label for="password" class="${properties.kcLabelClass}">${msg("password")}</label>
        <div class="${properties.kcInputGroup}">
          <span class="icon icon-lock"></span>
          <input id="password" name="password" type="password" class="${properties.kcInputClass} pwd"
                 autocomplete="current-password" required <#if usernameHidden??>autofocus</#if>
                 <#if hasError>aria-invalid="true" aria-describedby="input-error"</#if>>
          <button type="button" class="${properties.kcFormPasswordVisibilityButtonClass}" aria-controls="password"
                  aria-label="${msg("showPassword")}" data-password-toggle
                  data-icon-show="${properties.kcFormPasswordVisibilityIconShow}" data-icon-hide="${properties.kcFormPasswordVisibilityIconHide}"
                  data-label-show="${msg("showPassword")}" data-label-hide="${msg("hidePassword")}">
            <i class="${properties.kcFormPasswordVisibilityIconShow}" aria-hidden="true"></i>
          </button>
        </div>
      </div>

      <#if (realm.rememberMe && !usernameHidden??) || realm.resetPasswordAllowed>
        <div class="options">
          <#if realm.rememberMe && !usernameHidden??>
            <label><input id="rememberMe" name="rememberMe" type="checkbox" <#if login.rememberMe??>checked</#if>> ${msg("rememberMe")}</label>
          </#if>
          <#if realm.resetPasswordAllowed>
            <a href="${url.loginResetCredentialsUrl}">${msg("doForgotPassword")}</a>
          </#if>
        </div>
      </#if>

      <input type="hidden" id="id-hidden-input" name="credentialId" <#if auth.selectedCredential?has_content>value="${auth.selectedCredential}"</#if>>
      <button id="kc-login" name="login" type="submit" class="${properties.kcButtonClass} ${properties.kcButtonPrimaryClass}">${msg("doLogIn")}</button>
    </form>
    <script type="module" src="${url.resourcesPath}/js/passwordVisibility.js"></script>
  </#if>
</@layout.registrationLayout>
