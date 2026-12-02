import { chromium } from "playwright";

const browser = await chromium.launch({
  headless: true,
  args: [
    "--enable-webgl",
    "--ignore-gpu-blocklist",
    "--use-gl=angle",
    "--use-angle=swiftshader",
    "--enable-unsafe-swiftshader",
    "--disable-dev-shm-usage"
  ]
});

try {
  const page = await browser.newPage({
    viewport: { width: 420, height: 780 },
    deviceScaleFactor: 1
  });

  const pageErrors = [];
  const failedRequests = [];
  page.on("pageerror", error => pageErrors.push(error.stack || error.message));
  page.on("requestfailed", request => failedRequests.push({ url: request.url(), error: request.failure()?.errorText || "unknown" }));
  page.on("console", message => {
    if (message.type() === "error") pageErrors.push(message.text());
  });

  await page.addInitScript(() => {
    window.AssilianoNative = {
      onAvatarTap() {},
      onAvatarReady() { window.__assilianoReady = true; },
      onAvatarError(message) { window.__assilianoError = String(message); }
    };
  });

  await page.goto("http://127.0.0.1:4173/index.html", {
    waitUntil: "domcontentloaded",
    timeout: 30000
  });

  await page.waitForFunction(
    () => window.__assilianoReady === true || typeof window.__assilianoError === "string",
    null,
    { timeout: 30000 }
  ).catch(() => {});

  const result = await page.evaluate(() => ({
    ready: window.__assilianoReady === true,
    error: window.__assilianoError || null,
    canvasCount: document.querySelectorAll("canvas").length,
    canvasWidth: document.querySelector("canvas")?.width || 0,
    canvasHeight: document.querySelector("canvas")?.height || 0,
    pageText: document.body.innerText.slice(0, 500),
    readyState: document.readyState
  }));

  if (!result.ready || result.canvasCount < 1 || result.canvasWidth < 1 || result.canvasHeight < 1) {
    throw new Error("3D avatar did not render: " + JSON.stringify(result) + " | PAGE ERRORS: " + pageErrors.join(" | ") + " | FAILED REQUESTS: " + JSON.stringify(failedRequests));
  }

  await page.waitForTimeout(1200);
  const visualCheck = await page.evaluate(() => ({
    rigged: window.__assilianoRigged === true,
    animationFrames: window.__assilianoAnimationFrames || 0,
    canvasHeight: document.querySelector("canvas")?.height || 0,
    viewportHeight: window.innerHeight
  }));
  if (!visualCheck.rigged || visualCheck.animationFrames < 10 || visualCheck.canvasHeight < visualCheck.viewportHeight * 0.7) {
    throw new Error("3D avatar stage/animation check failed: " + JSON.stringify(visualCheck));
  }
  console.log("ASSILIANO_3D_ANIMATION_OK " + JSON.stringify(visualCheck));
  await page.screenshot({ path: "artifacts/assiliano-3d-preview.png" });
  console.log("ASSILIANO_3D_SMOKE_TEST_OK " + JSON.stringify(result));
} finally {
  await browser.close();
}
