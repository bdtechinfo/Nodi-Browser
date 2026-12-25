/* Shared URL contract for the overlay, toolbar and native host. */
var NodiMedia = (() => {
  function normalize(value) {
    try {
      const url = new URL(value);
      if (url.protocol !== 'https:' || url.username || url.password || url.port ||
          !url.hostname.includes('.') || /(?:^|\.)(?:localhost|local)$|^[\d.]+$/.test(url.hostname)) return null;
      const path = decodeURIComponent(url.pathname);
      if (!/\.(mp4|webm|mkv|m4v|mov|avi|3gp|flv|mpeg|mpg|ts|m3u8|mpd)$/i.test(path) ||
          /\/init(?:[-_.](?:v|a|video|audio|track)?\d+)*\.(?:mp4|m4s)$/i.test(path)) return null;
      url.hash = '';
      return url.href.length <= 8192 ? url.href : null;
    } catch { return null; }
  }
  function handoff(url) {
    return 'nodidm://download/v1?url=' + encodeURIComponent(url);
  }
  return {normalize, handoff};
})();
