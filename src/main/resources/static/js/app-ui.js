(function () {
    // 1. Slide-out left drawer
    const openBtn = document.getElementById('drawer-open-btn');
    const closeBtn = document.getElementById('drawer-close-btn');
    const drawer = document.getElementById('x-drawer');
    const backdrop = document.getElementById('x-drawer-backdrop');

    function openDrawer() {
        if (!drawer || !backdrop) return;
        drawer.classList.add('is-open');
        backdrop.classList.add('is-open');
        drawer.setAttribute('aria-hidden', 'false');
        if (openBtn) openBtn.setAttribute('aria-expanded', 'true');
        document.body.style.overflow = 'hidden';
    }

    function closeDrawer() {
        if (!drawer || !backdrop) return;
        drawer.classList.remove('is-open');
        backdrop.classList.remove('is-open');
        drawer.setAttribute('aria-hidden', 'true');
        if (openBtn) openBtn.setAttribute('aria-expanded', 'false');
        document.body.style.overflow = '';
    }

    if (openBtn) openBtn.addEventListener('click', openDrawer);
    if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
    if (backdrop) backdrop.addEventListener('click', closeDrawer);

    // 2. Compose Note Modal
    const openComposeBtn = document.getElementById('open-compose-btn');
    const closeComposeBtn = document.getElementById('close-compose-btn');
    const composeModal = document.getElementById('compose-modal');
    const composeBackdrop = document.getElementById('compose-backdrop');
    const visibilitySelect = document.getElementById('noteVisibility');
    const groupWrap = document.getElementById('noteGroupWrap');

    function openCompose() {
        if (!composeModal || !composeBackdrop) return;
        composeModal.classList.add('is-open');
        composeBackdrop.classList.add('is-open');
        composeModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }

    function closeCompose() {
        if (!composeModal || !composeBackdrop) return;
        composeModal.classList.remove('is-open');
        composeBackdrop.classList.remove('is-open');
        composeModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }

    if (openComposeBtn) openComposeBtn.addEventListener('click', openCompose);
    if (closeComposeBtn) closeComposeBtn.addEventListener('click', closeCompose);
    if (composeBackdrop) composeBackdrop.addEventListener('click', closeCompose);

    if (visibilitySelect && groupWrap) {
        const groupSelect = document.getElementById('noteGroupId');
        const syncGroupField = () => {
            const isGroup = visibilitySelect.value === 'GROUP';
            groupWrap.hidden = !isGroup;
            if (groupSelect) groupSelect.required = isGroup;
        };
        visibilitySelect.addEventListener('change', syncGroupField);
        syncGroupField();
    }

    // 2b. Edit Note Modal
    const editModal = document.getElementById('edit-modal');
    const editBackdrop = document.getElementById('edit-backdrop');
    const closeEditBtn = document.getElementById('close-edit-btn');
    const editForm = document.getElementById('edit-note-form');
    const editTitle = document.getElementById('editNoteTitle');
    const editCategory = document.getElementById('editNoteCategory');
    const editVisibility = document.getElementById('editNoteVisibility');
    const editGroupWrap = document.getElementById('editNoteGroupWrap');
    const editGroupId = document.getElementById('editNoteGroupId');
    const editContent = document.getElementById('editNoteContent');
    const editTags = document.getElementById('editNoteTags');
    const editAttachment = document.getElementById('editNoteAttachment');
    const editNoChangeAlert = document.getElementById('edit-no-change-alert');
    let editInitialState = null;

    function syncEditGroupField() {
        if (!editVisibility || !editGroupWrap) return;
        const isGroup = editVisibility.value === 'GROUP';
        editGroupWrap.hidden = !isGroup;
        if (editGroupId) editGroupId.required = isGroup;
    }

    function openEditModal(btn) {
        if (!editModal || !editBackdrop || !editForm) return;
        const id = btn.getAttribute('data-id');
        editForm.setAttribute('action', '/notes/' + id + '/edit');
        if (editTitle) editTitle.value = btn.getAttribute('data-title') || '';
        if (editCategory) editCategory.value = btn.getAttribute('data-category') || '';
        if (editContent) editContent.value = btn.getAttribute('data-content') || '';
        if (editTags) editTags.value = btn.getAttribute('data-tags') || '';
        if (editVisibility) editVisibility.value = btn.getAttribute('data-visibility') || 'PRIVATE';
        if (editGroupId) editGroupId.value = btn.getAttribute('data-group-id') || '';
        if (editAttachment) editAttachment.value = '';
        if (editNoChangeAlert) editNoChangeAlert.hidden = true;

        editInitialState = {
            title: (editTitle ? editTitle.value : '').trim(),
            category: (editCategory ? editCategory.value : '').trim(),
            content: (editContent ? editContent.value : '').trim(),
            tags: (editTags ? editTags.value : '').trim(),
            visibility: editVisibility ? editVisibility.value : 'PRIVATE',
            groupId: editGroupId ? editGroupId.value : ''
        };

        syncEditGroupField();
        editModal.classList.add('is-open');
        editBackdrop.classList.add('is-open');
        editModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }

    if (editForm) {
        editForm.addEventListener('submit', (e) => {
            if (!editInitialState) return;
            const hasNewFile = editAttachment && editAttachment.files && editAttachment.files.length > 0;
            const currentGroup = (editVisibility && editVisibility.value === 'GROUP' && editGroupId) ? editGroupId.value : '';
            const initialGroup = editInitialState.visibility === 'GROUP' ? editInitialState.groupId : '';

            const unchanged = !hasNewFile
                && (editTitle ? editTitle.value.trim() : '') === editInitialState.title
                && (editCategory ? editCategory.value.trim() : '') === editInitialState.category
                && (editContent ? editContent.value.trim() : '') === editInitialState.content
                && (editTags ? editTags.value.trim() : '') === editInitialState.tags
                && (editVisibility ? editVisibility.value : 'PRIVATE') === editInitialState.visibility
                && currentGroup === initialGroup;

            if (unchanged) {
                e.preventDefault();
                if (editNoChangeAlert) editNoChangeAlert.hidden = false;
            }
        });

        [editTitle, editCategory, editContent, editTags, editVisibility, editGroupId, editAttachment].forEach((el) => {
            if (!el) return;
            const hideAlert = () => { if (editNoChangeAlert) editNoChangeAlert.hidden = true; };
            el.addEventListener('input', hideAlert);
            el.addEventListener('change', hideAlert);
        });
    }

    function closeEditModal() {
        if (!editModal || !editBackdrop) return;
        editModal.classList.remove('is-open');
        editBackdrop.classList.remove('is-open');
        editModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }

    document.querySelectorAll('.js-edit-note-btn').forEach((btn) => {
        btn.addEventListener('click', () => openEditModal(btn));
    });
    if (closeEditBtn) closeEditBtn.addEventListener('click', closeEditModal);
    if (editBackdrop) editBackdrop.addEventListener('click', closeEditModal);
    if (editVisibility) editVisibility.addEventListener('change', syncEditGroupField);

    // 2c. Centered Delete Confirmation Modal
    const deleteModal = document.getElementById('delete-modal');
    const deleteBackdrop = document.getElementById('delete-backdrop');
    const cancelDeleteBtn = document.getElementById('cancel-delete-btn');
    const deleteForm = document.getElementById('delete-note-form');
    const deleteTitle = document.getElementById('delete-modal-title');

    function openDeleteModal(btn) {
        if (!deleteModal || !deleteBackdrop || !deleteForm) return;
        const id = btn.getAttribute('data-id');
        const title = btn.getAttribute('data-title') || '';
        deleteForm.setAttribute('action', '/notes/' + id + '/delete');
        if (deleteTitle) {
            deleteTitle.textContent = title ? title + ' silinsin mi?' : 'Not silinsin mi?';
        }
        deleteModal.classList.add('is-open');
        deleteBackdrop.classList.add('is-open');
        deleteModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }

    function closeDeleteModal() {
        if (!deleteModal || !deleteBackdrop) return;
        deleteModal.classList.remove('is-open');
        deleteBackdrop.classList.remove('is-open');
        deleteModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }

    document.querySelectorAll('.js-delete-note-btn').forEach((btn) => {
        btn.addEventListener('click', () => openDeleteModal(btn));
    });
    document.querySelectorAll('.js-delete-doc-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
            if (!deleteModal || !deleteBackdrop || !deleteForm) return;
            const id = btn.getAttribute('data-id');
            const title = btn.getAttribute('data-title') || '';
            deleteForm.setAttribute('action', '/documents/' + id + '/delete');
            if (deleteTitle) {
                deleteTitle.textContent = title ? title + ' silinsin mi?' : 'Belge silinsin mi?';
            }
            deleteModal.classList.add('is-open');
            deleteBackdrop.classList.add('is-open');
            deleteModal.setAttribute('aria-hidden', 'false');
            document.body.style.overflow = 'hidden';
        });
    });
    if (cancelDeleteBtn) cancelDeleteBtn.addEventListener('click', closeDeleteModal);
    if (deleteBackdrop) deleteBackdrop.addEventListener('click', closeDeleteModal);

    // 2e. Document Upload & Share Modals
    const openDocUploadBtn = document.getElementById('open-doc-upload-btn');
    const closeDocUploadBtn = document.getElementById('close-doc-upload-btn');
    const docUploadModal = document.getElementById('doc-upload-modal');
    const docUploadBackdrop = document.getElementById('doc-upload-backdrop');

    function openDocUpload() {
        if (!docUploadModal || !docUploadBackdrop) return;
        docUploadModal.classList.add('is-open');
        docUploadBackdrop.classList.add('is-open');
        docUploadModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }
    function closeDocUpload() {
        if (!docUploadModal || !docUploadBackdrop) return;
        docUploadModal.classList.remove('is-open');
        docUploadBackdrop.classList.remove('is-open');
        docUploadModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }
    if (openDocUploadBtn) openDocUploadBtn.addEventListener('click', openDocUpload);
    if (closeDocUploadBtn) closeDocUploadBtn.addEventListener('click', closeDocUpload);
    if (docUploadBackdrop) docUploadBackdrop.addEventListener('click', closeDocUpload);

    // 2f. Create Study Group Modal
    const openGroupBtn = document.getElementById('open-group-modal-btn');
    const closeGroupBtn = document.getElementById('close-group-modal-btn');
    const groupModal = document.getElementById('group-create-modal');
    const groupBackdrop = document.getElementById('group-create-backdrop');

    function openGroupModal() {
        if (!groupModal || !groupBackdrop) return;
        groupModal.classList.add('is-open');
        groupBackdrop.classList.add('is-open');
        groupModal.setAttribute('aria-hidden', 'false');
        document.body.style.overflow = 'hidden';
    }
    function closeGroupModal() {
        if (!groupModal || !groupBackdrop) return;
        groupModal.classList.remove('is-open');
        groupBackdrop.classList.remove('is-open');
        groupModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }
    if (openGroupBtn) openGroupBtn.addEventListener('click', openGroupModal);
    if (closeGroupBtn) closeGroupBtn.addEventListener('click', closeGroupModal);
    if (groupBackdrop) groupBackdrop.addEventListener('click', closeGroupModal);

    // 2g. Live Member Search & Toggleable "Üye Ekle" Panel in Study Groups
    document.querySelectorAll('.js-toggle-add-member').forEach((btn) => {
        btn.addEventListener('click', () => {
            const card = btn.closest('.panel-card') || btn.parentElement;
            const panel = card ? card.querySelector('.add-member-panel') : null;
            if (!panel) return;
            const willOpen = panel.hidden;
            panel.hidden = !willOpen;
            btn.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
            if (willOpen) {
                const input = panel.querySelector('.js-member-filter-input');
                if (input) input.focus();
            }
        });
    });

    document.querySelectorAll('.js-close-add-member').forEach((closeBtn) => {
        closeBtn.addEventListener('click', () => {
            const card = closeBtn.closest('.panel-card');
            const panel = closeBtn.closest('.add-member-panel');
            if (panel) panel.hidden = true;
            const toggleBtn = card ? card.querySelector('.js-toggle-add-member') : null;
            if (toggleBtn) toggleBtn.setAttribute('aria-expanded', 'false');
        });
    });

    document.querySelectorAll('.js-member-filter-input').forEach((input) => {
        input.addEventListener('input', () => {
            const q = input.value.trim().toLowerCase().replace(/^@/, '');
            const scope = input.closest('form') || input.parentElement;
            if (!scope) return;
            scope.querySelectorAll('.member-picker-item').forEach((item) => {
                const hay = (item.getAttribute('data-search') || item.textContent || '').toLowerCase();
                item.hidden = q.length > 0 && !hay.includes(q);
            });
        });
    });

    function showTempInlineError(el, msg) {
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        clearTimeout(el._hideTimer);
        el._hideTimer = setTimeout(() => {
            el.hidden = true;
        }, 3500);
    }

    // Inline validation on "Üye Ekle" panel (stays open, shows temporary warning)
    document.querySelectorAll('.add-member-panel').forEach((form) => {
        form.addEventListener('submit', (e) => {
            const checked = form.querySelectorAll('input[name="memberUsernames"]:checked');
            const textInput = form.querySelector('input[name="username"]');
            const typed = textInput ? textInput.value.trim() : '';
            if (checked.length === 0 && typed.length === 0) {
                e.preventDefault();
                showTempInlineError(form.querySelector('.js-add-member-error'), 'Lütfen eklenecek en az bir üye seçin.');
            }
        });
    });

    // Inline duplicate group check on "Yeni Çalışma Grubu Oluştur" modal (stays open, shows temporary warning)
    const createGroupForm = groupModal ? groupModal.querySelector('form') : null;
    const createGroupError = document.getElementById('group-create-error');
    if (createGroupForm) {
        createGroupForm.addEventListener('submit', (e) => {
            const nameInput = createGroupForm.querySelector('input[name="name"]');
            const enteredName = nameInput ? nameInput.value.trim().toLowerCase() : '';
            if (!enteredName) return;

            const groupsSection = document.querySelector('.groups-section');
            const currentUsername = groupsSection ? (groupsSection.getAttribute('data-current-username') || '').toLowerCase() : '';
            const selectedSet = new Set();
            if (currentUsername) selectedSet.add(currentUsername);
            createGroupForm.querySelectorAll('input[name="memberUsernames"]:checked').forEach((cb) => {
                selectedSet.add(cb.value.trim().toLowerCase());
            });
            const selectedKey = Array.from(selectedSet).sort().join(',');

            let isDuplicate = false;
            document.querySelectorAll('.groups-grid .panel-card[data-group-name]').forEach((card) => {
                const existingName = (card.getAttribute('data-group-name') || '').trim().toLowerCase();
                if (existingName !== enteredName) return;
                const existingMembers = new Set();
                card.querySelectorAll('.member-chip').forEach((chip) => {
                    existingMembers.add((chip.textContent || '').trim().replace(/^@/, '').toLowerCase());
                });
                if (Array.from(existingMembers).sort().join(',') === selectedKey) {
                    isDuplicate = true;
                }
            });

            if (isDuplicate) {
                e.preventDefault();
                showTempInlineError(createGroupError, 'Aynı isim ve aynı üyelerle zaten bir çalışma grubunuz var.');
            }
        });
    }

    const docShareModal = document.getElementById('doc-share-modal');
    const docShareBackdrop = document.getElementById('doc-share-backdrop');
    const closeDocShareBtn = document.getElementById('close-doc-share-btn');
    const docShareForm = document.getElementById('doc-share-form');
    const docShareSubtitle = document.getElementById('doc-share-subtitle');

    function closeDocShare() {
        if (!docShareModal || !docShareBackdrop) return;
        docShareModal.classList.remove('is-open');
        docShareBackdrop.classList.remove('is-open');
        docShareModal.setAttribute('aria-hidden', 'true');
        document.body.style.overflow = '';
    }
    document.querySelectorAll('.js-share-doc-btn').forEach((btn) => {
        btn.addEventListener('click', () => {
            if (!docShareModal || !docShareBackdrop || !docShareForm) return;
            const id = btn.getAttribute('data-id');
            const title = btn.getAttribute('data-title') || '';
            docShareForm.setAttribute('action', '/documents/' + id + '/share');
            if (docShareSubtitle) {
                docShareSubtitle.textContent = title ? '"' + title + '" belgesini göndermek istediğin kullanıcıyı seç.' : '';
            }
            docShareModal.classList.add('is-open');
            docShareBackdrop.classList.add('is-open');
            docShareModal.setAttribute('aria-hidden', 'false');
            document.body.style.overflow = 'hidden';
        });
    });
    if (closeDocShareBtn) closeDocShareBtn.addEventListener('click', closeDocShare);
    if (docShareBackdrop) docShareBackdrop.addEventListener('click', closeDocShare);

    // 2d. Purple Ring -> Checkmark Feedback ("Yüklendi" / "Düzenlendi" / "Silindi")
    const uploadOverlay = document.getElementById('upload-status-overlay');
    const uploadLabel = document.getElementById('upload-status-label');

    function showUploadingSpinner() {
        if (!uploadOverlay) return;
        uploadOverlay.hidden = false;
        uploadOverlay.classList.remove('is-done', 'is-fading');
        uploadOverlay.classList.add('is-loading');
        if (uploadLabel) uploadLabel.textContent = 'Yükleniyor...';
    }

    function playInstantComplete(labelText) {
        if (!uploadOverlay) return;
        uploadOverlay.hidden = false;
        uploadOverlay.classList.remove('is-loading', 'is-done', 'is-fading');
        if (uploadLabel) uploadLabel.textContent = labelText;
        requestAnimationFrame(() => {
            requestAnimationFrame(() => {
                uploadOverlay.classList.add('is-done');
            });
        });
        setTimeout(() => {
            uploadOverlay.classList.add('is-fading');
        }, 1150);
        setTimeout(() => {
            uploadOverlay.hidden = true;
            uploadOverlay.classList.remove('is-done', 'is-fading');
            uploadOverlay.removeAttribute('data-action-feedback');
        }, 1480);
    }

    // Only show "Yükleniyor..." spinner for new note upload (NOT edit/delete)
    const createNoteForm = document.querySelector('.js-create-note-form');
    if (createNoteForm) {
        createNoteForm.addEventListener('submit', () => {
            if (createNoteForm.checkValidity()) {
                showUploadingSpinner();
            }
        });
    }

    const actionFeedback = uploadOverlay ? uploadOverlay.getAttribute('data-action-feedback') : '';
    if (actionFeedback === 'uploaded') {
        showUploadingSpinner();
        setTimeout(() => {
            uploadOverlay.classList.remove('is-loading');
            uploadOverlay.classList.add('is-done');
            if (uploadLabel) uploadLabel.textContent = 'Yüklendi';
        }, 420);
        setTimeout(() => {
            uploadOverlay.classList.add('is-fading');
        }, 1450);
        setTimeout(() => {
            uploadOverlay.hidden = true;
            uploadOverlay.classList.remove('is-done', 'is-fading');
            uploadOverlay.removeAttribute('data-action-feedback');
        }, 1780);
    } else if (actionFeedback === 'updated') {
        playInstantComplete('Düzenlendi');
    } else if (actionFeedback === 'deleted') {
        playInstantComplete('Silindi');
    } else if (actionFeedback === 'sent') {
        playInstantComplete('Gönderildi');
    }

    // 3. Separate Filter & Sort Popovers
    const popoverBtns = document.querySelectorAll('[data-popover-target]');
    const popovers = document.querySelectorAll('.tool-popover');

    function closeAllPopovers() {
        popovers.forEach((p) => { p.hidden = true; });
        popoverBtns.forEach((b) => {
            b.classList.remove('is-open');
            b.setAttribute('aria-expanded', 'false');
        });
    }

    popoverBtns.forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const target = document.getElementById(btn.getAttribute('data-popover-target'));
            if (!target) return;
            const willOpen = target.hidden;
            closeAllPopovers();
            if (willOpen) {
                target.hidden = false;
                btn.classList.add('is-open');
                btn.setAttribute('aria-expanded', 'true');
            }
        });
    });

    popovers.forEach((p) => {
        p.addEventListener('click', (e) => e.stopPropagation());
    });

    document.addEventListener('click', closeAllPopovers);

    // 4. Preserve scroll position on Ayarlar (/profile) & auto-hide temporary alerts
    const savedProfileScroll = sessionStorage.getItem('folio_profile_scroll_y');
    if (savedProfileScroll !== null && window.location.pathname.startsWith('/profile')) {
        sessionStorage.removeItem('folio_profile_scroll_y');
        requestAnimationFrame(() => window.scrollTo(0, parseInt(savedProfileScroll, 10) || 0));
    }
    if (window.location.pathname.startsWith('/profile')) {
        document.querySelectorAll('.profile-card form').forEach((form) => {
            form.addEventListener('submit', (e) => {
                if (!e.defaultPrevented) {
                    sessionStorage.setItem('folio_profile_scroll_y', String(window.scrollY));
                }
            });
        });
    }

    function showTempAlert(el, msg) {
        if (!el) return;
        el.textContent = msg;
        el.hidden = false;
        el.style.opacity = '1';
        clearTimeout(el._hideTimer);
        el._hideTimer = setTimeout(() => {
            el.style.transition = 'opacity 0.3s ease';
            el.style.opacity = '0';
            setTimeout(() => { el.hidden = true; }, 320);
        }, 3500);
    }

    const profileInfoForm = document.getElementById('profile-info-form');
    const infoClientError = document.getElementById('info-client-error');
    if (profileInfoForm) {
        profileInfoForm.addEventListener('submit', (e) => {
            const initFull = (profileInfoForm.getAttribute('data-initial-fullname') || '').trim();
            const initUser = (profileInfoForm.getAttribute('data-initial-username') || '').trim();
            const curFull = (profileInfoForm.querySelector('#fullName')?.value || '').trim();
            const curUser = (profileInfoForm.querySelector('#profileUsername')?.value || '').trim();
            if (curFull === initFull && curUser === initUser) {
                e.preventDefault();
                showTempAlert(infoClientError, 'Herhangi bir değişiklik yapmadınız.');
            }
        });
    }

    const profilePrivacyForm = document.getElementById('profile-privacy-form');
    const privacyClientError = document.getElementById('privacy-client-error');
    if (profilePrivacyForm) {
        profilePrivacyForm.addEventListener('submit', (e) => {
            const curPrivate = profilePrivacyForm.getAttribute('data-current-private') === 'true';
            const selectedRadio = profilePrivacyForm.querySelector('input[name="privateAccount"]:checked');
            const selectedPrivate = selectedRadio && selectedRadio.value === 'true';
            if (selectedPrivate === curPrivate) {
                e.preventDefault();
                showTempAlert(privacyClientError, curPrivate
                        ? 'Hesabınız zaten Gizli Hesap olarak seçili.'
                        : 'Hesabınız zaten Herkese Açık Hesap olarak seçili.');
            }
        });
    }

    document.querySelectorAll('.js-auto-hide-alert').forEach((el) => {
        setTimeout(() => {
            el.style.transition = 'opacity 0.3s ease';
            el.style.opacity = '0';
            setTimeout(() => { el.hidden = true; }, 320);
        }, 3500);
    });

    // 4a. Strict image-only validation on avatar file picker
    const avatarInput = document.getElementById('avatar');
    const avatarClientError = document.getElementById('avatar-client-error');
    if (avatarInput) {
        avatarInput.addEventListener('change', () => {
            const file = avatarInput.files && avatarInput.files[0];
            if (!file) return;
            const allowedTypes = ['image/png', 'image/jpeg', 'image/webp'];
            const lowerName = (file.name || '').toLowerCase();
            const allowedExt = /\.(png|jpe?g|webp)$/.test(lowerName);
            if (!allowedExt || (file.type && !allowedTypes.includes(file.type.toLowerCase()))) {
                avatarInput.value = '';
                if (avatarClientError) {
                    avatarClientError.textContent = 'Sadece resim dosyaları (PNG, JPG, JPEG, WEBP) seçebilirsiniz.';
                    avatarClientError.hidden = false;
                    avatarClientError.style.opacity = '1';
                    clearTimeout(avatarClientError._hideTimer);
                    avatarClientError._hideTimer = setTimeout(() => {
                        avatarClientError.hidden = true;
                    }, 3500);
                }
            }
        });
    }

    // 4b. Profile Notlar / Belgeler Tabs
    const profileTabBtns = document.querySelectorAll('[data-profile-tab]');
    profileTabBtns.forEach((btn) => {
        btn.addEventListener('click', () => {
            const targetId = btn.getAttribute('data-profile-tab');
            const container = btn.closest('.profile-card') || document;
            container.querySelectorAll('[data-profile-tab]').forEach((b) => {
                const active = b === btn;
                b.classList.toggle('is-active', active);
                b.setAttribute('aria-selected', active ? 'true' : 'false');
            });
            container.querySelectorAll('[data-profile-panel]').forEach((panel) => {
                panel.hidden = panel.id !== targetId;
            });
        });
    });

    // 5. Profile 3-Dot Card Menus
    function closeAllDotMenus() {
        document.querySelectorAll('.card-dots-menu').forEach((m) => { m.hidden = true; });
        document.querySelectorAll('.card-dots-btn').forEach((b) => b.setAttribute('aria-expanded', 'false'));
    }
    document.querySelectorAll('.card-dots-btn').forEach((btn) => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            const menu = btn.parentElement ? btn.parentElement.querySelector('.card-dots-menu') : null;
            if (!menu) return;
            const willOpen = menu.hidden;
            closeAllDotMenus();
            if (willOpen) {
                menu.hidden = false;
                btn.setAttribute('aria-expanded', 'true');
            }
        });
    });
    document.querySelectorAll('.card-dots-menu').forEach((menu) => {
        menu.addEventListener('click', (e) => {
            if (e.target.closest('.js-delete-note-btn, .js-delete-doc-btn')) {
                closeAllDotMenus();
            }
        });
    });

    // 6. Chat '+' Attach File or Document Popover
    const chatAttachBtn = document.getElementById('chat-attach-btn');
    const chatAttachPopover = document.getElementById('chat-attach-popover');
    const chatStepRoot = document.getElementById('chat-attach-step-root');
    const chatStepDocs = document.getElementById('chat-attach-step-docs');
    const chatUploadFileBtn = document.getElementById('chat-upload-file-btn');
    const chatOpenDocsBtn = document.getElementById('chat-open-docs-btn');
    const chatAttachBackBtn = document.getElementById('chat-attach-back-btn');
    const chatFileInput = document.getElementById('chat-file-input');
    const chatDocIdInput = document.getElementById('chat-doc-id');
    const chatContentInput = document.getElementById('chat-content-input');

    function resetChatAttachStep() {
        if (chatStepRoot) chatStepRoot.hidden = false;
        if (chatStepDocs) chatStepDocs.hidden = true;
    }
    function closeChatAttach() {
        if (chatAttachPopover) chatAttachPopover.hidden = true;
        if (chatAttachBtn) chatAttachBtn.setAttribute('aria-expanded', 'false');
        resetChatAttachStep();
    }
    if (chatAttachBtn && chatAttachPopover) {
        chatAttachBtn.addEventListener('click', (e) => {
            e.stopPropagation();
            const willOpen = chatAttachPopover.hidden;
            resetChatAttachStep();
            chatAttachPopover.hidden = !willOpen;
            chatAttachBtn.setAttribute('aria-expanded', willOpen ? 'true' : 'false');
        });
        chatAttachPopover.addEventListener('click', (e) => e.stopPropagation());
    }
    if (chatOpenDocsBtn) {
        chatOpenDocsBtn.addEventListener('click', () => {
            if (chatStepRoot) chatStepRoot.hidden = true;
            if (chatStepDocs) chatStepDocs.hidden = false;
        });
    }
    if (chatAttachBackBtn) {
        chatAttachBackBtn.addEventListener('click', resetChatAttachStep);
    }
    if (chatUploadFileBtn && chatFileInput) {
        chatUploadFileBtn.addEventListener('click', () => {
            closeChatAttach();
            chatFileInput.click();
        });
        chatFileInput.addEventListener('change', () => {
            if (chatFileInput.files && chatFileInput.files.length > 0) {
                if (chatDocIdInput) chatDocIdInput.value = '';
                if (chatAttachBtn) chatAttachBtn.classList.add('has-file');
                if (chatContentInput) {
                    chatContentInput.placeholder = 'Dosya seçildi: ' + chatFileInput.files[0].name + ' — Gönder\'e basabilirsin';
                }
            } else {
                if (chatAttachBtn) chatAttachBtn.classList.remove('has-file');
                if (chatContentInput) chatContentInput.placeholder = 'Mesaj yaz...';
            }
        });
    }
    document.querySelectorAll('.js-pick-chat-doc').forEach((btn) => {
        btn.addEventListener('click', () => {
            if (chatFileInput) chatFileInput.value = '';
            if (chatDocIdInput) chatDocIdInput.value = btn.getAttribute('data-id') || '';
            if (chatAttachBtn) chatAttachBtn.classList.add('has-file');
            if (chatContentInput) {
                const label = btn.getAttribute('data-label') || 'Belge';
                chatContentInput.placeholder = 'Belge seçildi: ' + label + ' — Gönder\'e basabilirsin';
            }
            closeChatAttach();
        });
    });

    // 7. Auto-restore unfiltered list when clearing an active search input
    document.querySelectorAll('.feed-search-bar input[type="search"]').forEach((searchInput) => {
        const hadInitialQuery = (searchInput.defaultValue || '').trim().length > 0;
        if (!hadInitialQuery) return;
        const form = searchInput.closest('form');
        if (!form) return;

        let submitted = false;
        const restoreIfCleared = () => {
            if (!submitted && searchInput.value.trim() === '') {
                submitted = true;
                form.submit();
            }
        };
        searchInput.addEventListener('search', restoreIfCleared);
        searchInput.addEventListener('input', restoreIfCleared);
    });

    document.addEventListener('click', () => {
        closeAllDotMenus();
        closeChatAttach();
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeDrawer();
            closeCompose();
            closeEditModal();
            closeDeleteModal();
            closeDocUpload();
            closeDocShare();
            closeGroupModal();
            closeAllPopovers();
            closeAllDotMenus();
            closeChatAttach();
        }
    });
})();
