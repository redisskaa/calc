 (function() {
            function removeHeader() {
                document.querySelector('header.c-header_withCHeaderVariables__mGcce')?.remove();
                document.querySelector('[data-at="header"]')?.remove();
            }

            removeHeader();

            new MutationObserver(removeHeader)
                .observe(document.body, { childList: true, subtree: true });
        })();

 (function() {
     const hide = () => {
         document.querySelectorAll('a').forEach(a => {
             if (a.textContent.trim() === 'Выбрать товар' || a.href.includes('/dpkrasnodar')) {
                 a.remove();
             }
         });
     };

     hide();

     new MutationObserver(hide).observe(document.body, {
         childList: true,
         subtree: true
     });
 })();