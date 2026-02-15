// Panel Toggle Functions
function togglePanel(panelName, action) {
    const panel = document.getElementById(`panel-${panelName}`);
    const showBtn = document.getElementById(`panel-${panelName}-show`);

    if (action === 'hide') {
        panel.classList.add('collapsed');
        showBtn.classList.remove('hidden');
    } else if (action === 'show') {
        panel.classList.remove('collapsed');
        showBtn.classList.add('hidden');
    }
}

// ========== 세션 관리 ==========
let currentSessionId = null;
let searchDebounceTimer = null;

function toggleSessionSidebar() {
    const sidebar = document.getElementById('session-sidebar');
    const overlay = document.getElementById('session-sidebar-overlay');
    if (sidebar.classList.contains('open')) {
        closeSessionSidebar();
    } else {
        sidebar.classList.add('open');
        overlay.classList.remove('hidden');
        loadSessionList();
    }
}

function closeSessionSidebar() {
    document.getElementById('session-sidebar').classList.remove('open');
    document.getElementById('session-sidebar-overlay').classList.add('hidden');
    closeAllDropdowns();
}

function loadSessionList() {
    const listEl = document.getElementById('session-list');
    listEl.innerHTML = '<div class="session-loading">불러오는 중...</div>';

    fetch('/api/chat/sessions')
        .then(r => r.json())
        .then(sessions => {
            if (sessions.length === 0) {
                listEl.innerHTML = '<div class="session-empty">대화 기록이 없습니다.<br>새 대화를 시작해보세요.</div>';
                return;
            }
            renderSessionList(sessions, listEl);
        })
        .catch(() => {
            listEl.innerHTML = '<div class="session-empty">목록을 불러올 수 없습니다.</div>';
        });
}

function renderSessionList(sessions, container) {
    container.innerHTML = '';
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    const yesterday = new Date(today); yesterday.setDate(today.getDate() - 1);
    const weekAgo = new Date(today); weekAgo.setDate(today.getDate() - 7);

    // 고정된 세션과 일반 세션 분리
    const pinned = sessions.filter(s => s.pinned);
    const unpinned = sessions.filter(s => !s.pinned);

    // 고정 그룹
    if (pinned.length > 0) {
        const header = document.createElement('div');
        header.className = 'session-date-group';
        header.innerHTML = '<span class="pin-icon-small">&#128204;</span> 고정됨';
        container.appendChild(header);
        pinned.forEach(session => {
            container.appendChild(createSessionItem(session, now, today));
        });
    }

    // 일반 세션 날짜별 그룹핑
    let currentGroup = '';
    unpinned.forEach(session => {
        const updated = new Date(session.updatedAt);
        let group;
        if (updated >= today) group = '오늘';
        else if (updated >= yesterday) group = '어제';
        else if (updated >= weekAgo) group = '이번 주';
        else group = '이전';

        if (group !== currentGroup) {
            currentGroup = group;
            const header = document.createElement('div');
            header.className = 'session-date-group';
            header.textContent = group;
            container.appendChild(header);
        }
        container.appendChild(createSessionItem(session, now, today));
    });
}

function createSessionItem(session, now, today) {
    const item = document.createElement('div');
    item.className = 'session-item' + (session.id === currentSessionId ? ' active' : '');
    item.dataset.sessionId = session.id;
    item.onclick = (e) => {
        if (e.target.closest('.session-more-btn') || e.target.closest('.session-dropdown-menu')) return;
        loadSession(session.id);
    };

    const updated = new Date(session.updatedAt);
    const timeStr = formatTime(updated);
    const pinLabel = session.pinned ? '고정 해제' : '고정';

    item.innerHTML = `
        <div class="session-item-top">
            ${session.pinned ? '<span class="session-pin-icon" title="고정됨">&#128204;</span>' : ''}
            <div class="session-item-title">${escapeHtml(session.title)}</div>
            <div class="session-more-wrapper">
                <button class="session-more-btn" onclick="event.stopPropagation(); toggleSessionDropdown(event, ${session.id})" title="더보기">&#8942;</button>
                <div class="session-dropdown-menu hidden" id="session-dropdown-${session.id}">
                    <div class="session-dropdown-item" onclick="event.stopPropagation(); pinSession(${session.id})">${pinLabel}</div>
                    <div class="session-dropdown-item" onclick="event.stopPropagation(); renameSessionInline(${session.id})">이름 변경</div>
                    <div class="session-dropdown-item session-dropdown-danger" onclick="event.stopPropagation(); deleteSessionDirect(${session.id})">삭제</div>
                </div>
            </div>
        </div>
        <div class="session-item-preview">${escapeHtml(session.lastMessage || '')}</div>
        <div class="session-item-meta">
            <span>${timeStr}</span>
            <span>${session.messageCount}개 메시지</span>
        </div>
    `;
    return item;
}

function formatTime(date) {
    const now = new Date();
    const today = new Date(now.getFullYear(), now.getMonth(), now.getDate());
    if (date >= today) {
        return date.toLocaleTimeString('ko-KR', { hour: '2-digit', minute: '2-digit' });
    }
    return date.toLocaleDateString('ko-KR', { month: 'short', day: 'numeric' });
}

function createNewSession() {
    currentSessionId = null;
    // 채팅 영역 초기화
    const chatMessages = document.getElementById('chat-messages');
    chatMessages.innerHTML = `
        <div class="welcome-message">
            <p>안녕하세요! 무엇을 도와드릴까요? &#128522;</p>
        </div>
    `;
    clearReferencePanel();
    closeSessionSidebar();
    // 활성 세션 표시 해제
    document.querySelectorAll('.session-item').forEach(el => el.classList.remove('active'));
}

function loadSession(sessionId) {
    currentSessionId = sessionId;
    const chatMessages = document.getElementById('chat-messages');
    chatMessages.innerHTML = '<div style="text-align:center;padding:40px;color:#555;">대화를 불러오는 중...</div>';
    clearReferencePanel();

    fetch(`/api/chat/sessions/${sessionId}/messages`)
        .then(r => r.json())
        .then(messages => {
            chatMessages.innerHTML = '';
            if (messages.length === 0) {
                chatMessages.innerHTML = '<div class="welcome-message"><p>이 대화에 메시지가 없습니다.</p></div>';
                return;
            }
            messages.forEach(msg => {
                // 사용자 메시지
                const userDiv = document.createElement('div');
                userDiv.className = 'message user-message';
                userDiv.innerHTML = `<div class="message-content"><p>${escapeHtml(msg.message)}</p></div>`;
                chatMessages.appendChild(userDiv);

                // AI 응답
                if (msg.response) {
                    const aiDiv = document.createElement('div');
                    aiDiv.className = 'message ai-message';
                    aiDiv.innerHTML = `<div class="message-content"><p>${escapeHtml(msg.response)}</p></div>`;
                    chatMessages.appendChild(aiDiv);
                }
            });
            chatMessages.scrollTop = chatMessages.scrollHeight;
        })
        .catch(() => {
            chatMessages.innerHTML = '<div style="text-align:center;padding:40px;color:#f44336;">대화를 불러올 수 없습니다.</div>';
        });

    // 사이드바에서 활성 표시
    document.querySelectorAll('.session-item').forEach(el => {
        el.classList.toggle('active', el.dataset.sessionId == sessionId);
    });
    closeSessionSidebar();
}

// 검색
function handleSessionSearch(keyword) {
    clearTimeout(searchDebounceTimer);
    searchDebounceTimer = setTimeout(() => {
        if (!keyword || keyword.trim().length === 0) {
            loadSessionList();
            return;
        }
        const listEl = document.getElementById('session-list');
        listEl.innerHTML = '<div class="session-loading">검색 중...</div>';

        fetch(`/api/chat/sessions/search?q=${encodeURIComponent(keyword.trim())}`)
            .then(r => r.json())
            .then(results => {
                if (results.length === 0) {
                    listEl.innerHTML = `<div class="session-empty">"${escapeHtml(keyword)}"에 대한 결과가 없습니다.</div>`;
                    return;
                }
                listEl.innerHTML = '';
                results.forEach(result => {
                    const item = document.createElement('div');
                    item.className = 'session-item' + (result.sessionId === currentSessionId ? ' active' : '');
                    item.dataset.sessionId = result.sessionId;
                    item.onclick = () => loadSession(result.sessionId);

                    item.innerHTML = `
                        <div class="session-item-title">${escapeHtml(result.sessionTitle)}</div>
                        <div class="session-search-match">${escapeHtml(result.matchedMessage)}</div>
                    `;
                    listEl.appendChild(item);
                });
            })
            .catch(() => {
                listEl.innerHTML = '<div class="session-empty">검색에 실패했습니다.</div>';
            });
    }, 300);
}

// ========== 3-dot 드롭다운 메뉴 ==========
let openDropdownId = null;

function toggleSessionDropdown(e, sessionId) {
    e.stopPropagation();
    closeAllDropdowns();

    const dropdown = document.getElementById(`session-dropdown-${sessionId}`);
    if (!dropdown) return;

    if (openDropdownId === sessionId) {
        openDropdownId = null;
        return;
    }

    dropdown.classList.remove('hidden');
    openDropdownId = sessionId;
}

function closeAllDropdowns() {
    document.querySelectorAll('.session-dropdown-menu').forEach(el => el.classList.add('hidden'));
    openDropdownId = null;
}

document.addEventListener('click', function(e) {
    if (!e.target.closest('.session-more-wrapper')) {
        closeAllDropdowns();
    }
});

function pinSession(id) {
    closeAllDropdowns();

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
    const headers = {};
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    fetch(`/api/chat/sessions/${id}/pin`, { method: 'PUT', headers })
        .then(() => loadSessionList())
        .catch(() => alert('고정 설정에 실패했습니다.'));
}

function deleteSessionDirect(id) {
    closeAllDropdowns();
    if (!confirm('이 대화를 삭제하시겠습니까?')) return;

    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
    const headers = {};
    if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

    fetch(`/api/chat/sessions/${id}`, { method: 'DELETE', headers })
        .then(() => {
            if (currentSessionId === id) {
                createNewSession();
            }
            loadSessionList();
        })
        .catch(() => alert('삭제에 실패했습니다.'));
}

function renameSessionInline(id) {
    closeAllDropdowns();

    const item = document.querySelector(`.session-item[data-session-id="${id}"]`);
    if (!item) return;

    const titleEl = item.querySelector('.session-item-title');
    const oldTitle = titleEl.textContent;

    const input = document.createElement('input');
    input.type = 'text';
    input.className = 'session-rename-input';
    input.value = oldTitle;
    titleEl.replaceWith(input);
    input.focus();
    input.select();

    const doRename = () => {
        const newTitle = input.value.trim();
        if (newTitle && newTitle !== oldTitle) {
            const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
            const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;
            const headers = { 'Content-Type': 'application/json' };
            if (csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;

            fetch(`/api/chat/sessions/${id}/title`, {
                method: 'PUT',
                headers,
                body: JSON.stringify({ title: newTitle })
            }).then(() => loadSessionList());
        } else {
            loadSessionList();
        }
    };

    input.addEventListener('blur', doRename);
    input.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') { e.preventDefault(); input.blur(); }
        if (e.key === 'Escape') { input.value = oldTitle; input.blur(); }
    });
}

// Send Message Function
let isSending = false;

function sendMessage() {
    // 중복 실행 방지
    if (isSending) return;

    const input = document.getElementById('chat-input');
    const message = input.value.trim();

    if (!message) return;

    isSending = true;

    const chatMessages = document.getElementById('chat-messages');
    const sendBtn = document.querySelector('.send-btn');

    // Remove welcome message if exists
    const welcomeMessage = chatMessages.querySelector('.welcome-message');
    if (welcomeMessage) {
        welcomeMessage.remove();
    }

    // Add user message
    const userMessageDiv = document.createElement('div');
    userMessageDiv.className = 'message user-message';
    userMessageDiv.innerHTML = `
        <div class="message-content">
            <p>${escapeHtml(message)}</p>
        </div>
    `;
    chatMessages.appendChild(userMessageDiv);

    // Clear input and disable button
    input.value = '';
    sendBtn.disabled = true;
    sendBtn.textContent = '전송 중...';

    // Scroll to bottom
    chatMessages.scrollTop = chatMessages.scrollHeight;

    // Add loading indicator
    const loadingDiv = document.createElement('div');
    loadingDiv.className = 'message ai-message loading';
    loadingDiv.innerHTML = `
        <div class="message-content">
            <p class="typing-indicator">응답을 생성하고 있습니다<span class="dots">...</span></p>
        </div>
    `;
    chatMessages.appendChild(loadingDiv);
    chatMessages.scrollTop = chatMessages.scrollHeight;

    // Get CSRF token
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    const headers = {
        'Content-Type': 'application/json'
    };
    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    // 체크된 문서 ID 수집 (RAG용)
    const documentIds = Array.from(document.querySelectorAll('.document-checkbox:checked'))
        .map(cb => parseInt(cb.dataset.id));

    // Send to server (세션 ID 포함)
    const requestBody = { message: message, documentIds: documentIds };
    if (currentSessionId) {
        requestBody.sessionId = currentSessionId;
    }

    fetch('/api/chat', {
        method: 'POST',
        headers: headers,
        body: JSON.stringify(requestBody)
    })
    .then(response => {
        if (!response.ok) {
            throw new Error('채팅 요청 실패');
        }
        return response.json();
    })
    .then(data => {
        // Remove loading indicator
        loadingDiv.remove();

        if (data.error) {
            // 에러 응답: 표 형태로 모델/오류/원인 표시
            const errorDiv = document.createElement('div');
            errorDiv.className = 'message ai-message error';
            const errorCode = data.errorCode > 0 ? data.errorCode : '-';
            errorDiv.innerHTML = `
                <div class="message-content">
                    <table class="error-table">
                        <thead>
                            <tr>
                                <th>모델</th>
                                <th>오류</th>
                                <th>원인</th>
                            </tr>
                        </thead>
                        <tbody>
                            <tr>
                                <td>${escapeHtml(data.errorModel || '알 수 없음')}</td>
                                <td>${escapeHtml(String(errorCode))}</td>
                                <td>${escapeHtml(data.errorCause || '알 수 없는 오류')}</td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            `;
            chatMessages.appendChild(errorDiv);
        } else {
            // 정상 응답
            const aiMessageDiv = document.createElement('div');
            aiMessageDiv.className = 'message ai-message';
            aiMessageDiv.innerHTML = `
                <div class="message-content">
                    <p>${escapeHtml(data.response)}</p>
                </div>
            `;
            chatMessages.appendChild(aiMessageDiv);

            // RAG 근거 패널 업데이트
            if (data.references && data.references.length > 0) {
                updateReferencePanel(data.references);
            }
        }
        // 새 세션이 생성된 경우 sessionId 저장
        if (data.sessionId && !currentSessionId) {
            currentSessionId = data.sessionId;
        }
        // 응답에 모델명이 있으면 뱃지 업데이트
        if (data.llmName) {
            updateModelBadge(data.llmName);
        }
        chatMessages.scrollTop = chatMessages.scrollHeight;
    })
    .catch(error => {
        console.error('채팅 오류:', error);
        // Remove loading indicator
        loadingDiv.remove();

        // 네트워크 오류 등 fetch 자체 실패 시
        const errorDiv = document.createElement('div');
        errorDiv.className = 'message ai-message error';
        errorDiv.innerHTML = `
            <div class="message-content">
                <table class="error-table">
                    <thead>
                        <tr>
                            <th>모델</th>
                            <th>오류</th>
                            <th>원인</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr>
                            <td>-</td>
                            <td>연결 실패</td>
                            <td>서버에 연결할 수 없습니다. 네트워크 연결을 확인해주세요</td>
                        </tr>
                    </tbody>
                </table>
            </div>
        `;
        chatMessages.appendChild(errorDiv);
        chatMessages.scrollTop = chatMessages.scrollHeight;
    })
    .finally(() => {
        // Re-enable button
        sendBtn.disabled = false;
        sendBtn.textContent = '전송';
        isSending = false;
    });
}

// Escape HTML to prevent XSS
function escapeHtml(text) {
    const div = document.createElement('div');
    div.textContent = text;
    return div.innerHTML;
}

// Enter key to send message (한글 IME 조합 중 Enter 처리)
let isComposing = false;

document.addEventListener('DOMContentLoaded', function() {
    const chatInput = document.getElementById('chat-input');
    if (chatInput) {
        chatInput.addEventListener('compositionstart', function() {
            isComposing = true;
        });
        chatInput.addEventListener('compositionend', function() {
            isComposing = false;
        });
        chatInput.addEventListener('keydown', function(e) {
            if (e.key === 'Enter' && !e.shiftKey && !isComposing) {
                e.preventDefault();
                sendMessage();
            }
        });
    }

    // File input change handler
    const fileInput = document.getElementById('file-input');
    if (fileInput) {
        fileInput.addEventListener('change', function(e) {
            handleFileUpload(e.target.files);
        });
    }

    // 현재 선택된 모델 로드
    loadCurrentModel();

    // 문서 목록 로드
    reloadDocuments();
});

// 현재 모델 표시
function loadCurrentModel() {
    fetch('/api/chat/current-model')
        .then(response => response.json())
        .then(data => {
            updateModelBadge(data.display);
        })
        .catch(error => {
            console.error('현재 모델 로드 실패:', error);
            updateModelBadge('모델 미설정');
        });
}

function updateModelBadge(modelName) {
    const badge = document.getElementById('current-model-badge');
    if (!badge) return;
    badge.textContent = modelName;
    badge.title = '현재 사용 중인 모델: ' + modelName;
    if (!modelName || modelName === '모델 미설정') {
        badge.classList.add('no-model');
    } else {
        badge.classList.remove('no-model');
    }
}

// Document Functions
function reloadDocuments() {
    const listBody = document.getElementById('document-list-body');
    if (!listBody) return;

    listBody.innerHTML = '<div style="text-align:center;padding:20px;color:#666;">로딩 중...</div>';

    fetch('/api/documents')
        .then(response => {
            if (!response.ok) throw new Error('문서 목록 로드 실패');
            return response.json();
        })
        .then(documents => {
            listBody.innerHTML = '';

            if (documents.length === 0) {
                listBody.innerHTML = '<div style="text-align:center;padding:20px;color:#666;font-size:13px;">업로드된 문서가 없습니다</div>';
                return;
            }

            let hasProcessing = false;
            documents.forEach(doc => {
                const item = document.createElement('div');
                item.className = 'document-item';
                const isProcessing = doc.chunkCount === 0;
                if (isProcessing) hasProcessing = true;

                const statusClass = isProcessing ? 'processing' : 'ready';
                const statusTitle = isProcessing ? 'RAG 전처리 중...' : `준비 완료 (${doc.chunkCount}개 청크)`;

                item.innerHTML = `
                    <span class="status-circle ${statusClass}" title="${statusTitle}">●</span>
                    <span class="document-filename" title="${escapeHtml(doc.fileName)}">${escapeHtml(doc.fileName)}</span>
                    ${isProcessing
                        ? '<span class="processing-label">처리 중...</span>'
                        : ''
                    }
                    <input type="checkbox" class="document-checkbox" data-id="${doc.id}" />
                `;
                listBody.appendChild(item);
            });

            // 처리 중인 문서가 있으면 5초 후 자동 새로고침
            if (hasProcessing) {
                setTimeout(() => reloadDocuments(), 5000);
            }
        })
        .catch(error => {
            console.error('문서 목록 로드 실패:', error);
            listBody.innerHTML = '<div style="text-align:center;padding:20px;color:#f44336;font-size:13px;">문서 목록을 불러올 수 없습니다</div>';
        });
}

let isUploading = false;

function handleFileUpload(files) {
    if (!files || files.length === 0) return;
    if (isUploading) return;

    isUploading = true;

    // 업로드 중 UI 표시
    const listBody = document.getElementById('document-list-body');
    const fileNames = Array.from(files).map(f => f.name);
    const uploadingHtml = `
        <div class="upload-status">
            <div class="upload-spinner"></div>
            <span>문서 업로딩 중... (${fileNames.length}개)</span>
            <div class="upload-file-list">${fileNames.map(n => `<div class="upload-file-name">${escapeHtml(n)}</div>`).join('')}</div>
            <div class="upload-sub-text">텍스트 추출 및 RAG 전처리가 진행됩니다. 잠시 기다려주세요.</div>
        </div>
    `;
    // 기존 목록 아래에 업로딩 상태 추가
    const uploadStatusDiv = document.createElement('div');
    uploadStatusDiv.id = 'upload-status-indicator';
    uploadStatusDiv.innerHTML = uploadingHtml;
    if (listBody) listBody.appendChild(uploadStatusDiv);

    const uploadPromises = [];

    for (let i = 0; i < files.length; i++) {
        const formData = new FormData();
        formData.append('file', files[i]);

        // CSRF는 현재 disable이므로 별도 헤더 불필요
        uploadPromises.push(
            fetch('/api/documents/upload', {
                method: 'POST',
                body: formData
            })
            .then(response => {
                if (!response.ok) throw new Error('업로드 실패: ' + files[i].name);
                return response.json();
            })
        );
    }

    Promise.all(uploadPromises)
        .then(results => {
            console.log('업로드 완료:', results.length, '개 파일');
            // 업로드 후 문서 목록 자동 새로고침
            reloadDocuments();
        })
        .catch(error => {
            console.error('파일 업로드 실패:', error);
            alert('파일 업로드에 실패했습니다.');
            // 실패 시에도 상태 표시 제거
            const indicator = document.getElementById('upload-status-indicator');
            if (indicator) indicator.remove();
        })
        .finally(() => {
            isUploading = false;
            // Reset file input
            document.getElementById('file-input').value = '';
        });
}

// Delete Selected Documents
function deleteSelectedDocuments() {
    const checkboxes = document.querySelectorAll('.document-checkbox:checked');

    if (checkboxes.length === 0) {
        alert('삭제할 문서를 선택해주세요.');
        return;
    }

    const confirmed = confirm(`선택한 ${checkboxes.length}건의 문서를 삭제하시겠습니까?`);
    if (!confirmed) return;

    const ids = Array.from(checkboxes).map(cb => parseInt(cb.dataset.id));

    // Get CSRF token
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    const headers = {
        'Content-Type': 'application/json'
    };
    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    fetch('/api/documents', {
        method: 'DELETE',
        headers: headers,
        body: JSON.stringify({ ids: ids })
    })
    .then(response => {
        if (!response.ok) throw new Error('문서 삭제 실패');
        return response.json();
    })
    .then(data => {
        alert(data.message || '문서가 삭제되었습니다.');
        reloadDocuments();
    })
    .catch(error => {
        console.error('문서 삭제 실패:', error);
        alert('문서 삭제에 실패했습니다.');
    });
}

// Upload Settings Modal Functions
function openUploadSettingsModal() {
    const modal = document.getElementById('upload-settings-modal');
    modal.classList.remove('hidden');

    // LLM 목록 로드 후 저장된 설정 로드 (loadUploadSettings 내부에서 loadLLMList 호출)
    loadUploadSettings();
}

function closeUploadSettingsModal() {
    const modal = document.getElementById('upload-settings-modal');
    modal.classList.add('hidden');
}

function loadLLMList() {
    return fetch('/api/admin/llm-models')
        .then(response => response.json())
        .then(data => {
            const select = document.getElementById('llm-select');
            // 기존 옵션 제거 (첫번째 placeholder 제외)
            while (select.options.length > 1) {
                select.remove(1);
            }
            // 활성화된 모델만 필터링하여 추가
            data.filter(llm => llm.isActive).forEach(llm => {
                const option = document.createElement('option');
                option.value = llm.id;
                option.textContent = `${llm.name} (${llm.provider})`;
                select.appendChild(option);
            });
        })
        .catch(error => {
            console.error('LLM 목록 로드 실패:', error);
        });
}

function loadUploadSettings() {
    // LLM 목록이 먼저 로드된 후 설정을 적용 (삭제된 모델 ID는 드롭다운에 없으므로 자동으로 빈 값)
    loadLLMList().then(() => {
        fetch('/api/user/settings/upload')
            .then(response => {
                if (response.ok) {
                    return response.json();
                }
                return null;
            })
            .then(data => {
                if (data) {
                    const select = document.getElementById('llm-select');
                    const llmIdStr = data.llmId ? String(data.llmId) : '';
                    // 드롭다운에 해당 옵션이 있는 경우만 선택, 없으면 "LLM을 선택하세요"로 유지
                    const optionExists = Array.from(select.options).some(opt => opt.value === llmIdStr);
                    select.value = optionExists ? llmIdStr : '';
                    document.getElementById('prompt-text').value = data.promptText || '';
                    document.getElementById('chunk-size').value = data.chunkSize || 1000;
                    document.getElementById('chunk-overlap').value = data.chunkOverlap || 200;
                }
            })
            .catch(error => {
                console.error('설정 로드 실패:', error);
            });
    });
}

function saveUploadSettings() {
    const llmValue = document.getElementById('llm-select').value;
    const settings = {
        llmId: llmValue ? parseInt(llmValue) : null,
        promptText: document.getElementById('prompt-text').value,
        chunkSize: parseInt(document.getElementById('chunk-size').value) || 1000,
        chunkOverlap: parseInt(document.getElementById('chunk-overlap').value) || 200
    };

    // Get CSRF token
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content;
    const csrfHeader = document.querySelector('meta[name="_csrf_header"]')?.content;

    const headers = {
        'Content-Type': 'application/json'
    };
    if (csrfToken && csrfHeader) {
        headers[csrfHeader] = csrfToken;
    }

    fetch('/api/user/settings/upload', {
        method: 'POST',
        headers: headers,
        body: JSON.stringify(settings)
    })
        .then(response => {
            if (response.ok) {
                alert('설정이 저장되었습니다.');
                closeUploadSettingsModal();
                // 모델 뱃지 업데이트
                loadCurrentModel();
            } else {
                throw new Error('저장 실패');
            }
        })
        .catch(error => {
            console.error('설정 저장 실패:', error);
            alert('설정 저장에 실패했습니다.');
        });
}

// RAG 근거 패널 업데이트
function updateReferencePanel(references) {
    const referenceList = document.querySelector('.reference-list');
    if (!referenceList) return;

    // 기존 내용 초기화
    referenceList.innerHTML = '';

    references.forEach((ref, index) => {
        const refItem = document.createElement('div');
        refItem.className = 'reference-item';

        const scorePercent = (ref.score * 100).toFixed(1);

        refItem.innerHTML = `
            <div class="reference-header">
                <span class="reference-index">참고 ${index + 1}</span>
                <span class="reference-score">유사도: ${scorePercent}%</span>
            </div>
            <div class="reference-content">${escapeHtml(ref.content)}</div>
            <div class="reference-meta">
                문서 ID: ${ref.documentId} · 청크 #${ref.chunkIndex}
            </div>
        `;
        referenceList.appendChild(refItem);
    });

    // 근거 패널이 숨겨져 있으면 자동으로 표시
    const panel = document.getElementById('panel-reference');
    if (panel && panel.classList.contains('collapsed')) {
        togglePanel('reference', 'show');
    }
}

// 근거 패널 초기화 (새 대화 시작 등)
function clearReferencePanel() {
    const referenceList = document.querySelector('.reference-list');
    if (!referenceList) return;
    referenceList.innerHTML = '<p class="placeholder-text">참조된 문서가 여기에 표시됩니다</p>';
}

// ESC 키로 모달/사이드바 닫기
document.addEventListener('keydown', function(e) {
    if (e.key === 'Escape') {
        closeUploadSettingsModal();
        closeSessionSidebar();
    }
});
