<#-- Mise en page commune à toutes les pages de connexion (login, erreur, page expirée, déconnexion...) -->
<#macro registrationLayout bodyClass="" displayInfo=false displayMessage=true displayRequiredFields=false>
<!DOCTYPE html>
<html lang="${lang}">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="robots" content="noindex, nofollow">
  <title>${msg("loginTitle")}</title>
  <link rel="icon" href="${url.resourcesPath}/img/favicon.ico">
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet">
  <#list properties.styles?split(' ') as style>
    <link href="${url.resourcesPath}/${style}" rel="stylesheet">
  </#list>
  <script type="importmap">
    { "imports": { "rfc4648": "${url.resourcesCommonPath}/vendor/rfc4648/rfc4648.js" } }
  </script>
  <#if scripts??>
    <#list scripts as script>
      <script src="${script}"></script>
    </#list>
  </#if>
  <#-- Scripts standard de Keycloak : connexion faite dans un autre onglet, session expirée -->
  <script type="module">
    <#outputformat "JavaScript">
    import { startSessionPolling } from ${(url.resourcesPath + "/js/authChecker.js")?c};
    startSessionPolling(${url.ssoLoginInOtherTabsUrl?c});
    </#outputformat>
  </script>
  <#if authenticationSession??>
    <script type="module">
      <#outputformat "JavaScript">
      import { checkAuthSession } from ${(url.resourcesPath + "/js/authChecker.js")?c};
      checkAuthSession(${authenticationSession.authSessionIdHash?c});
      </#outputformat>
    </script>
  </#if>
</head>
<body data-page-id="login-${pageId}">
<div class="login">
  <aside class="brand-panel">
    <div class="bp-logo"><span class="bp-mark"><span class="icon icon-bank"></span></span> E-Bank</div>
    <span class="bp-orb" aria-hidden="true"></span>
    <div class="bp-text">
      <h2>Votre banque,<br>plus simple et plus intelligente.</h2>
      <ul>
        <li><span class="icon icon-wallet"></span> Comptes et opérations en temps réel</li>
        <li><span class="icon icon-cash"></span> Demandes de crédit depuis le web ou Telegram</li>
        <li><span class="icon icon-bell"></span> Notification dès la décision du conseiller</li>
      </ul>
    </div>
  </aside>

  <main class="form-panel">
    <div class="form-card">
      <h1 id="kc-page-title"><#nested "header"></h1>

      <#if auth?has_content && auth.showUsername() && !auth.showResetCredentials()>
        <#nested "show-username">
        <p class="sub">${auth.attemptedUsername} · <a id="reset-login" href="${url.loginRestartFlowUrl}">${msg("restartLoginTooltip")}</a></p>
      </#if>

      <#if displayMessage && message?has_content && (message.type != 'warning' || !isAppInitiatedAction??)>
        <div class="${properties.kcAlertClass} alert-${message.type}" role="alert">${kcSanitize(message.summary)?no_esc}</div>
      </#if>

      <#nested "form">

      <#if auth?has_content && auth.showTryAnotherWayLink()>
        <form id="kc-select-try-another-way-form" action="${url.loginAction}" method="post">
          <input type="hidden" name="tryAnotherWay" value="on">
          <a href="#" id="try-another-way" onclick="document.forms['kc-select-try-another-way-form'].requestSubmit();return false;">${msg("doTryAnotherWay")}</a>
        </form>
      </#if>

      <#nested "socialProviders">
      <#if displayInfo>
        <div id="kc-info"><#nested "info"></div>
      </#if>
    </div>
  </main>
</div>
</body>
</html>
</#macro>
