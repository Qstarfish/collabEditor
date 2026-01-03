import TurndownService from 'turndown';

// Mock document for turndown if running in worker
if (typeof self !== 'undefined' && typeof document === 'undefined') {
    // Basic mock to satisfy simple checks, though turndown usually relies on DOMParser
    // Turndown 7.x in browser mode uses DOMParser/document.
    // If we are in a worker, we don't have DOM access.
    // Turndown is designed for Node or Browser. In Worker, it's "Browser-like" but no DOM.
    // We might need a polyfill or a different approach.
    // However, the error 'document is not defined' confirms it tries to use document.
    // Solution: We cannot use TurndownService in a Web Worker easily without a DOM implementation like jsdom (too heavy).
    // ALTERNATIVE: Use commonmark or similar that is pure JS string parsing?
    // OR: Just fallback to main thread since we implemented fallback.
    // BUT: The user sees an error "Save failed".
    // Let's try to mock minimal document if possible, or just accept that Worker fails and we use fallback.
    // The issue is the user sees the error message.
    // We should make the fallback silent/successful.
}

const turndownService = new TurndownService();

self.onmessage = (e) => {
    const { id, html } = e.data;
    
    // DEBUG: Log incoming data
    console.log(`[Worker] Received HTML (length: ${html?.length || 0})`);
    
    try {
        const markdown = turndownService.turndown(html || '');
        
        // DEBUG: Log result
        console.log(`[Worker] Converted to Markdown (length: ${markdown.length})`);
        
        self.postMessage({ type: 'success', id, markdown });
    } catch (error) {
        // DEBUG: Log error
        console.error('[Worker] Conversion failed:', error);
        
        self.postMessage({ type: 'error', id, error: error.message });
    }
};
