import { useEffect, useRef, useState } from 'react';

export function useInfiniteScroll({ hasNextPage, isFetchingNextPage, isFetchNextPageError, fetchNextPage }) {
  const [sentinel, setSentinel] = useState(null);
  const fetchRef = useRef(fetchNextPage);

  useEffect(() => {
    fetchRef.current = fetchNextPage;
  }, [fetchNextPage]);

  useEffect(() => {
    if (!sentinel || !hasNextPage || isFetchingNextPage || isFetchNextPageError) return undefined;

    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry.isIntersecting) fetchRef.current();
      },
      { rootMargin: '400px' },
    );
    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [sentinel, hasNextPage, isFetchingNextPage, isFetchNextPageError]);

  return setSentinel;
}
