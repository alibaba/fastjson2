package com.alibaba.fastjson2.reader;

import com.alibaba.fastjson2.JSON;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class FieldReaderReferenceConcurrentTest {
    public static class Item {
        private long id;

        public long getId() {
            return id;
        }

        public void setId(long id) {
            this.id = id;
        }
    }

    public static class Req {
        private Item main;
        private Item alias;

        public Item getMain() {
            return main;
        }

        public void setMain(Item main) {
            this.main = main;
        }

        public Item getAlias() {
            return alias;
        }

        public void setAlias(Item alias) {
            this.alias = alias;
        }
    }

    @Test
    public void testConcurrentReferenceResolve() throws Exception {
        final int batch = 20;
        StringBuilder buf = new StringBuilder("[");
        for (int i = 0; i < batch; i++) {
            if (i > 0) {
                buf.append(',');
            }
            buf.append("{\"alias\":{\"id\":").append(i).append("},\"main\":{\"$ref\":\"$[").append(i).append("].alias\"}}");
        }
        final String text = buf.append(']').toString();

        final int threads = 8;
        final int rounds = 3000;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            final CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<Future<Integer>>();
            for (int t = 0; t < threads; t++) {
                futures.add(pool.submit(new Callable<Integer>() {
                    @Override
                    public Integer call() throws Exception {
                        start.await();
                        int wrong = 0;
                        for (int r = 0; r < rounds; r++) {
                            List<Req> list = JSON.parseArray(text, Req.class);
                            for (int i = 0; i < batch; i++) {
                                Req req = list.get(i);
                                if (req.getMain() != req.getAlias() || req.getMain().getId() != i) {
                                    wrong++;
                                    break;
                                }
                            }
                        }
                        return wrong;
                    }
                }));
            }
            start.countDown();

            int wrong = 0;
            for (Future<Integer> future : futures) {
                wrong += future.get();
            }
            assertEquals(0, wrong);
        } finally {
            pool.shutdownNow();
        }
    }
}
