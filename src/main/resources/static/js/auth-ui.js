(function () {
    // 1. Show / Hide Password Toggle with Eye & Eye-Slash Icons
    document.querySelectorAll('[data-toggle-password]').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.preventDefault();
            const targetId = btn.getAttribute('data-toggle-password');
            const input = document.getElementById(targetId);
            if (!input) return;

            const willShow = input.type === 'password';
            input.type = willShow ? 'text' : 'password';

            btn.classList.toggle('is-visible', willShow);
            btn.setAttribute('aria-pressed', String(willShow));
            btn.setAttribute('aria-label', willShow ? 'Şifreyi gizle' : 'Şifreyi göster');
        });
    });

    // 1b. Clear server error alert as soon as the user starts typing again
    const errorAlerts = document.querySelectorAll('.alert-error');
    if (errorAlerts.length) {
        document.querySelectorAll('.auth-card input').forEach((input) => {
            input.addEventListener('input', () => {
                errorAlerts.forEach((el) => {
                    el.hidden = true;
                });
            });
        });
    }

    // 1c. Auto-hide success alert (e.g. "Kayıt tamamlandı...") after 3.5 seconds
    document.querySelectorAll('.alert-success').forEach((el) => {
        setTimeout(() => {
            el.style.transition = 'opacity 0.3s ease';
            el.style.opacity = '0';
            setTimeout(() => {
                el.hidden = true;
            }, 320);
        }, 3500);
    });

    // 2. Password Strength Meter & Live Confirm-Password Match (Register Page)
    const passwordInput = document.getElementById('password');
    const confirmInput = document.getElementById('confirmPassword');
    const strengthWrap = document.getElementById('strength-wrap');
    const strengthBar = document.getElementById('strength-bar');
    const strengthLabel = document.getElementById('strength-label');
    const matchHint = document.getElementById('match-hint');
    const registerForm = document.getElementById('register-form');

    function evaluateStrength(val) {
        if (!val) return 0;
        let score = 0;
        if (val.length >= 4) score++;
        if (val.length >= 8) score++;
        if (/[A-Z]/.test(val) && /[a-z]/.test(val)) score++;
        if (/\d/.test(val) || /[^a-zA-Z0-9]/.test(val)) score++;
        return score;
    }

    function updateStrength() {
        if (!passwordInput || !strengthWrap || !strengthBar || !strengthLabel) return;
        const val = passwordInput.value;
        if (!val) {
            strengthWrap.hidden = true;
            return;
        }
        strengthWrap.hidden = false;
        const score = evaluateStrength(val);
        strengthBar.className = 'strength-bar';
        if (score <= 1) {
            strengthBar.classList.add('strength-weak');
            strengthLabel.textContent = 'Şifre gücü: Zayıf';
        } else if (score <= 2) {
            strengthBar.classList.add('strength-medium');
            strengthLabel.textContent = 'Şifre gücü: Orta';
        } else {
            strengthBar.classList.add('strength-strong');
            strengthLabel.textContent = 'Şifre gücü: Güçlü';
        }
    }

    function updateMatch() {
        if (!passwordInput || !confirmInput || !matchHint) return;
        const p1 = passwordInput.value;
        const p2 = confirmInput.value;
        if (!p2) {
            matchHint.hidden = true;
            confirmInput.setCustomValidity('');
            return;
        }
        matchHint.hidden = false;
        if (p1 === p2) {
            matchHint.textContent = 'Şifreler eşleşiyor';
            matchHint.className = 'match-hint match-ok';
            confirmInput.setCustomValidity('');
        } else {
            matchHint.textContent = 'Şifreler birbiriyle eşleşmiyor';
            matchHint.className = 'match-hint match-err';
            confirmInput.setCustomValidity('Şifreler birbiriyle eşleşmiyor.');
        }
    }

    if (passwordInput && confirmInput) {
        passwordInput.addEventListener('input', () => {
            updateStrength();
            updateMatch();
        });
        confirmInput.addEventListener('input', updateMatch);
    }

    if (registerForm) {
        registerForm.addEventListener('submit', () => {
            updateMatch();
        });
    }
})();
