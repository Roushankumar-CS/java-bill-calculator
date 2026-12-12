(function () {
    let mediaStream = null;
    let hasImageForOcr = false;

    window.updateMeterUnitsPreview = function () {
        const prevInput = document.getElementById("previousReading");
        const currInput = document.getElementById("currentReading");
        const box = document.getElementById("liveUnitsBox");
        const valEl = document.getElementById("liveUnitsValue");
        if (!prevInput || !currInput || !box || !valEl) return;

        const prevRaw = prevInput.value.trim();
        const currRaw = currInput.value.trim();
        if (prevRaw === "" || currRaw === "") {
            box.style.display = "none";
            return;
        }
        const prev = parseInt(prevRaw, 10);
        const curr = parseInt(currRaw, 10);
        if (Number.isNaN(prev) || Number.isNaN(curr)) {
            box.style.display = "none";
            return;
        }
        box.style.display = "block";
        if (curr < prev) {
            valEl.textContent = "Current reading is lower than previous reading";
            valEl.style.color = "var(--danger-text)";
        } else {
            valEl.textContent = (curr - prev) + " kWh";
            valEl.style.color = "var(--accent)";
        }
    };

    window.handleMeterFile = function (input) {
        if (!input || !input.files || !input.files[0]) return;
        const reader = new FileReader();
        reader.onload = function (e) {
            showPreview(e.target.result);
        };
        reader.readAsDataURL(input.files[0]);
    };

    window.startMeterCamera = function () {
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            showOcrStatus("Camera access is not supported in this browser. Please upload a meter photo instead.", true);
            return;
        }
        navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } })
            .then(function (stream) {
                mediaStream = stream;
                const video = document.getElementById("meterVideo");
                const cameraBox = document.getElementById("cameraBox");
                const captureBtn = document.getElementById("capturePhotoBtn");
                const stopBtn = document.getElementById("stopCameraBtn");
                if (video) video.srcObject = stream;
                if (cameraBox) cameraBox.style.display = "block";
                if (captureBtn) captureBtn.style.display = "inline-flex";
                if (stopBtn) stopBtn.style.display = "inline-flex";
                showOcrStatus("Camera ready. Align the meter digits and click Capture Photo.", false);
            })
            .catch(function () {
                showOcrStatus("Could not access camera permission. Please use Upload Meter Photo instead.", true);
            });
    };

    window.captureMeterFrame = function () {
        const video = document.getElementById("meterVideo");
        const canvas = document.getElementById("meterOcrCanvas");
        if (!video || !canvas || video.videoWidth === 0) return;

        canvas.width = video.videoWidth;
        canvas.height = video.videoHeight;
        const ctx = canvas.getContext("2d");
        ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
        const dataUrl = canvas.toDataURL("image/png");
        showPreview(dataUrl);
        stopMeterCamera();
    };

    window.stopMeterCamera = function () {
        if (mediaStream) {
            mediaStream.getTracks().forEach(function (t) { t.stop(); });
            mediaStream = null;
        }
        const cameraBox = document.getElementById("cameraBox");
        const captureBtn = document.getElementById("capturePhotoBtn");
        const stopBtn = document.getElementById("stopCameraBtn");
        if (cameraBox) cameraBox.style.display = "none";
        if (captureBtn) captureBtn.style.display = "none";
        if (stopBtn) stopBtn.style.display = "none";
    };

    function showPreview(dataUrl) {
        const previewBox = document.getElementById("previewBox");
        const img = document.getElementById("meterPreviewImg");
        const runBtn = document.getElementById("runOcrBtn");
        if (img) img.src = dataUrl;
        if (previewBox) previewBox.style.display = "block";
        if (runBtn) runBtn.style.display = "inline-flex";
        hasImageForOcr = true;
        showOcrStatus("Photo ready. Click Detect Reading (OCR) or enter the reading manually below.", false);
    }

    function preprocessForOcr(img) {
        const canvas = document.getElementById("meterOcrCanvas");
        const maxW = 1200;
        const scale = img.naturalWidth > maxW ? (maxW / img.naturalWidth) : 1;
        canvas.width = Math.max(1, Math.round(img.naturalWidth * scale));
        canvas.height = Math.max(1, Math.round(img.naturalHeight * scale));
        const ctx = canvas.getContext("2d");
        ctx.filter = "grayscale(100%) contrast(150%)";
        ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
        return canvas;
    }

    window.detectMeterReading = async function () {
        if (!hasImageForOcr) return;
        const img = document.getElementById("meterPreviewImg");
        const runBtn = document.getElementById("runOcrBtn");
        if (!img) return;

        if (!window.Tesseract) {
            showOcrStatus("OCR library is unavailable offline. Please type your current meter reading manually below.", true);
            return;
        }

        if (runBtn) runBtn.disabled = true;
        showOcrStatus("Scanning meter digits with OCR...", false);

        try {
            const canvas = preprocessForOcr(img);
            const ocrResult = await window.Tesseract.recognize(canvas, "eng", {
                tessedit_char_whitelist: "0123456789.kWh "
            });
            const rawText = (ocrResult && ocrResult.data && ocrResult.data.text) ? ocrResult.data.text : "";

            let detected = null;
            try {
                const resp = await fetch("/api/meter/parse-ocr", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({ text: rawText })
                });
                if (resp.ok) {
                    const parsed = await resp.json();
                    if (parsed.detected) {
                        detected = parsed.reading;
                    }
                }
            } catch (err) {
                const match = rawText.match(/\b\d{2,7}\b/);
                if (match) detected = parseInt(match[0], 10);
            }

            if (detected !== null) {
                const currInput = document.getElementById("currentReading");
                const badge = document.getElementById("ocrConfirmBadge");
                if (currInput) {
                    currInput.value = detected;
                    updateMeterUnitsPreview();
                }
                if (badge) badge.style.display = "inline-block";
                showOcrStatus("Detected reading: " + detected + " kWh. Please confirm or edit the Current Reading field before calculating.", false);
            } else {
                showOcrStatus("Could not detect clear meter digits from this photo. Please enter the reading manually below.", true);
            }
        } catch (err) {
            showOcrStatus("OCR scan failed. Please enter the reading manually below.", true);
        } finally {
            if (runBtn) runBtn.disabled = false;
        }
    };

    function showOcrStatus(message, isError) {
        const box = document.getElementById("ocrStatusBox");
        if (!box) return;
        box.textContent = message;
        box.className = isError ? "error-banner" : "explanation-box";
        box.style.display = "block";
    }

    updateMeterUnitsPreview();
})();
